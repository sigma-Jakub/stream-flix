USE streamflix;

CREATE OR REPLACE VIEW v_api_login_account AS
SELECT
    id,
    password_hash,
    email,
    status,
    application_role,
    blocked_until
FROM account;

CREATE OR REPLACE VIEW v_api_access_token AS
SELECT
    t.token_hash,
    t.account_id,
    a.application_role
FROM access_token t
JOIN account a ON a.id = t.account_id
WHERE t.revoked_at IS NULL
  AND t.expires_at > UTC_TIMESTAMP()
  AND a.status <> 'deactivated';

DELIMITER //

CREATE PROCEDURE sp_record_failed_login(
    IN p_account_id INT
)
BEGIN
    UPDATE account
    SET
        blocked_until = CASE
                            WHEN failed_login_count >= 2 THEN UTC_TIMESTAMP() + INTERVAL 15 MINUTE
                            ELSE blocked_until
            END,
        failed_login_count = CASE
                                 WHEN failed_login_count >= 2 THEN 0
                                 ELSE failed_login_count + 1
            END
    WHERE id = p_account_id;
END //

CREATE PROCEDURE sp_create_access_token(
    IN p_account_id INT,
    IN p_token_hash CHAR(64),
    IN p_expires_at DATETIME
)
BEGIN
    DECLARE EXIT HANDLER FOR SQLEXCEPTION
    BEGIN
        ROLLBACK;
        RESIGNAL;
    END;

    START TRANSACTION;

    UPDATE account
    SET
        failed_login_count = 0
    WHERE id = p_account_id;

    INSERT INTO access_token (account_id, token_hash, expires_at)
    VALUES (p_account_id, p_token_hash, p_expires_at);

    COMMIT;
END //

CREATE PROCEDURE sp_revoke_access_token(
    IN p_token_hash CHAR(64)
)
BEGIN
    UPDATE access_token
    SET
        revoked_at = UTC_TIMESTAMP()
    WHERE token_hash = p_token_hash
      AND revoked_at IS NULL;
END //

CREATE PROCEDURE sp_register_account(
    IN p_email VARCHAR(254),
    IN p_password_hash VARCHAR(255),
    IN p_token_hash CHAR(64),
    IN p_expires_at DATETIME,
    OUT p_account_id INT
)
BEGIN
    DECLARE EXIT HANDLER FOR SQLEXCEPTION
    BEGIN
        ROLLBACK;
        RESIGNAL;
    END;

    START TRANSACTION;

    INSERT INTO account (email, password_hash) VALUES (p_email, p_password_hash);
    SET p_account_id = LAST_INSERT_ID();

    INSERT INTO verification_token (account_id, token_hash, purpose, expires_at)
    VALUES (p_account_id, p_token_hash, 'activation', p_expires_at);

    COMMIT;
END //

DELIMITER ;

GRANT SELECT ON streamflix.v_api_login_account TO 'api_user_account'@'%';
GRANT SELECT ON streamflix.v_api_access_token TO 'api_user_account'@'%';

GRANT EXECUTE ON PROCEDURE streamflix.sp_record_failed_login
    TO 'api_user_account'@'%';

GRANT EXECUTE ON PROCEDURE streamflix.sp_create_access_token
    TO 'api_user_account'@'%';

GRANT EXECUTE ON PROCEDURE streamflix.sp_revoke_access_token
    TO 'api_user_account'@'%';

GRANT EXECUTE ON PROCEDURE streamflix.sp_register_account
    TO 'api_user_account'@'%';