USE streamflix;

-- The API filters each read by the authenticated account.
CREATE OR REPLACE VIEW v_api_profile AS
SELECT id, account_id, name, age_classification_id, image_url
FROM profile;

-- A profile without preferences starts with all content up to its age limit.
CREATE OR REPLACE VIEW v_api_preferences AS
SELECT p.id AS profile_id, p.account_id,
       UPPER(COALESCE(pref.preferred_title_type, 'all')) AS content_type,
       COALESCE(pref.minimum_age_classification_id,
                (SELECT id FROM age_classification ORDER BY minimum_age LIMIT 1)) AS min_id,
       COALESCE(pref.maximum_age_classification_id, p.age_classification_id) AS max_id
FROM profile p LEFT JOIN preference pref ON pref.profile_id = p.id;

CREATE OR REPLACE VIEW v_api_preference_genre AS
SELECT p.account_id, pref.profile_id, g.genre_id
FROM profile p JOIN preference pref ON pref.profile_id = p.id
JOIN preference_genre g ON g.preference_id = pref.id;

CREATE OR REPLACE VIEW v_api_preference_guide AS
SELECT p.account_id, pref.profile_id, g.viewing_guide_id
FROM profile p JOIN preference pref ON pref.profile_id = p.id
JOIN preference_viewing_guide g ON g.preference_id = pref.id;

DELIMITER //

-- Spring opens one transaction for each write. Locking the same account row
-- serializes competing changes, including two attempts to delete the last profiles.
CREATE OR REPLACE PROCEDURE sp_lock_profile(IN p_account INT, IN p_id INT)
BEGIN
    DECLARE v_account INT;
    DECLARE v_profile INT;
    SELECT id INTO v_account FROM account WHERE id = p_account FOR UPDATE;
    SELECT id INTO v_profile FROM profile WHERE account_id = p_account AND id = p_id FOR UPDATE;
    IF v_profile IS NULL THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'NOT_FOUND:Profile not found.';
    END IF;
END //

CREATE OR REPLACE PROCEDURE sp_create_profile(
    IN p_account INT, IN p_name VARCHAR(100), IN p_age INT, IN p_image VARCHAR(2048))
BEGIN
    DECLARE v_status VARCHAR(20);
    SELECT status INTO v_status FROM account WHERE id = p_account FOR UPDATE;
    IF v_status IS NULL OR v_status IN ('pending', 'deactivated') THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'FORBIDDEN:Account is not active.';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM age_classification WHERE id = p_age) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'BAD_REQUEST:Unknown age classification.';
    END IF;
    INSERT INTO profile (account_id, name, age_classification_id, image_url)
    VALUES (p_account, p_name, p_age, p_image);
    SELECT LAST_INSERT_ID();
END //

CREATE OR REPLACE PROCEDURE sp_update_profile(
    IN p_account INT, IN p_id INT, IN p_name VARCHAR(100), IN p_age INT, IN p_image VARCHAR(2048))
BEGIN
    DECLARE v_age INT;
    CALL sp_lock_profile(p_account, p_id);
    SELECT minimum_age INTO v_age FROM age_classification WHERE id = p_age;
    IF v_age IS NULL THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'BAD_REQUEST:Unknown age classification.';
    END IF;

    UPDATE profile SET name = p_name, age_classification_id = p_age, image_url = p_image
    WHERE id = p_id AND account_id = p_account;

    -- Keep narrower filters. Bring either bound above the new limit down to it.
    UPDATE preference pref
    LEFT JOIN age_classification lo ON lo.id = pref.minimum_age_classification_id
    LEFT JOIN age_classification hi ON hi.id = pref.maximum_age_classification_id
    SET pref.minimum_age_classification_id = IF(lo.minimum_age > v_age, p_age, pref.minimum_age_classification_id),
        pref.maximum_age_classification_id = IF(hi.minimum_age > v_age, p_age, pref.maximum_age_classification_id)
    WHERE pref.profile_id = p_id;
END //

CREATE OR REPLACE PROCEDURE sp_delete_profile(IN p_account INT, IN p_id INT)
BEGIN
    CALL sp_lock_profile(p_account, p_id);
    IF (SELECT COUNT(*) FROM profile WHERE account_id = p_account) <= 1 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'CONFLICT:You cannot delete your last profile.';
    END IF;

    DELETE FROM preference_genre WHERE preference_id IN (SELECT id FROM preference WHERE profile_id = p_id);
    DELETE FROM preference_viewing_guide WHERE preference_id IN (SELECT id FROM preference WHERE profile_id = p_id);
    DELETE FROM preference WHERE profile_id = p_id;
    DELETE FROM watch_list WHERE profile_id = p_id;
    DELETE FROM viewing_session WHERE profile_id = p_id;
    DELETE FROM profile WHERE id = p_id AND account_id = p_account;
END //

CREATE OR REPLACE PROCEDURE sp_replace_preferences(
    IN p_account INT, IN p_id INT, IN p_type VARCHAR(10), IN p_min INT, IN p_max INT,
    IN p_genres JSON, IN p_guides JSON)
BEGIN
    DECLARE v_limit INT;
    DECLARE v_min INT;
    DECLARE v_max INT;
    DECLARE v_pref INT;
    CALL sp_lock_profile(p_account, p_id);

    -- IDs are keys, not ages. Compare the actual minimum ages.
    SELECT a.minimum_age INTO v_limit FROM profile p
    JOIN age_classification a ON a.id = p.age_classification_id WHERE p.id = p_id;
    SELECT minimum_age INTO v_min FROM age_classification WHERE id = p_min;
    SELECT minimum_age INTO v_max FROM age_classification WHERE id = p_max;
    IF v_min IS NULL OR v_max IS NULL OR v_min > v_max OR v_max > v_limit THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'BAD_REQUEST:Choose a valid age range within the profile age.';
    END IF;

    INSERT INTO preference (profile_id, preferred_title_type, minimum_age_classification_id, maximum_age_classification_id)
    VALUES (p_id, LOWER(p_type), p_min, p_max)
    ON DUPLICATE KEY UPDATE preferred_title_type = LOWER(p_type),
        minimum_age_classification_id = p_min, maximum_age_classification_id = p_max;
    SELECT id INTO v_pref FROM preference WHERE profile_id = p_id;

    -- Replace both lists. JSON_TABLE turns the submitted arrays into rows.
    -- A missing ID causes the entire transaction to roll back, including deletes.
    DELETE FROM preference_genre WHERE preference_id = v_pref;
    INSERT INTO preference_genre (preference_id, genre_id)
    SELECT v_pref, g.id FROM JSON_TABLE(p_genres, '$[*]' COLUMNS (id INT PATH '$')) ids
    JOIN genre g ON g.id = ids.id;
    IF ROW_COUNT() <> JSON_LENGTH(p_genres) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'BAD_REQUEST:Unknown genre.';
    END IF;

    DELETE FROM preference_viewing_guide WHERE preference_id = v_pref;
    INSERT INTO preference_viewing_guide (preference_id, viewing_guide_id)
    SELECT v_pref, g.id FROM JSON_TABLE(p_guides, '$[*]' COLUMNS (id INT PATH '$')) ids
    JOIN viewing_guide g ON g.id = ids.id;
    IF ROW_COUNT() <> JSON_LENGTH(p_guides) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'BAD_REQUEST:Unknown viewing guideline.';
    END IF;
END //

DELIMITER ;

GRANT SELECT ON streamflix.v_api_profile TO 'api_user_account'@'%';
GRANT SELECT ON streamflix.v_api_preferences TO 'api_user_account'@'%';
GRANT SELECT ON streamflix.v_api_preference_genre TO 'api_user_account'@'%';
GRANT SELECT ON streamflix.v_api_preference_guide TO 'api_user_account'@'%';
GRANT EXECUTE ON PROCEDURE streamflix.sp_create_profile TO 'api_user_account'@'%';
GRANT EXECUTE ON PROCEDURE streamflix.sp_update_profile TO 'api_user_account'@'%';
GRANT EXECUTE ON PROCEDURE streamflix.sp_delete_profile TO 'api_user_account'@'%';
GRANT EXECUTE ON PROCEDURE streamflix.sp_replace_preferences TO 'api_user_account'@'%';
