USE streamflix;

CREATE OR REPLACE VIEW v_api_genre AS
SELECT
    id,
    name
FROM genre;

CREATE OR REPLACE VIEW v_api_viewing_guide AS
SELECT
    id,
    name
FROM viewing_guide;

CREATE OR REPLACE VIEW v_api_age_classification AS
SELECT
    id,
    CASE
        WHEN minimum_age = 0 THEN 'All ages'
        ELSE CONCAT(minimum_age, '+')
    END AS name,
    minimum_age
FROM age_classification;

GRANT SELECT ON streamflix.v_api_genre TO 'api_user_account'@'%';
GRANT SELECT ON streamflix.v_api_viewing_guide TO 'api_user_account'@'%';
GRANT SELECT ON streamflix.v_api_age_classification TO 'api_user_account'@'%';