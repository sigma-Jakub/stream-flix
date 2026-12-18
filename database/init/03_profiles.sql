USE streamflix;

-- The API needs account_id to filter the list, but never returns it to the browser.
CREATE OR REPLACE VIEW v_api_profile AS
SELECT id, account_id, name, age_classification_id, image_url
FROM profile;

GRANT SELECT ON streamflix.v_api_profile TO 'api_user_account'@'%';
