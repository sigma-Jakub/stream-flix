-- test data for streamflix
-- only run this once in an empty demo database, after the other init files
-- all names, emails and passwords are made-up test examples
-- passwords are stored as BCrypt hashes, the demo passwords are in the README
-- the dates use the time this script runs, so trials and blocks are easy to test
-- the expired invitation uses its status, there is no invitation expiry column

USE streamflix;
SET time_zone = '+00:00';

-- these variables save the dates we use more than once
SET @now = UTC_TIMESTAMP();
SET @today = DATE(@now);
SET @month_start = DATE_FORMAT(@today, '%Y-%m-01');
SET @discount_start = DATE_SUB(@month_start, INTERVAL 1 MONTH);
SET @discount_end = DATE_ADD(@discount_start, INTERVAL 3 MONTH);

START TRANSACTION;

-- 1. fixed lists used by the other tables

INSERT INTO age_classification (id, minimum_age)
VALUES
    (1, 0),
    (2, 6),
    (3, 9),
    (4, 12),
    (5, 16),
    (6, 18);

INSERT INTO genre (id, name)
VALUES
    (1, 'Comedy'),
    (2, 'Adventure'),
    (3, 'Animation'),
    (4, 'Drama'),
    (5, 'Thriller');

INSERT INTO viewing_guide (id, name)
VALUES
    (1, 'Violence'),
    (2, 'Fear'),
    (3, 'Coarse language');

INSERT INTO quality (id, name, quality_rank)
VALUES
    (1, 'SD', 1),
    (2, 'HD', 2),
    (3, 'UHD', 3);

-- 2. accounts, profiles and preferences
-- the account scenarios and their passwords are listed in the README

INSERT INTO account (id, email, password_hash, status, application_role, is_verified, failed_login_count, blocked_until, trial_ends_at)
VALUES
    (1, 'trial@example.test', '$2a$12$3CCW9D1WrZcVhHNzNkqbsukCJ62JjqyHsoBQxcpjvWQkUTv8zv.fO', 'active', 'account_holder', TRUE, 0, NULL, DATE_ADD(@now, INTERVAL 5 DAY)),
    (2, 'unverified@example.test', '$2a$12$2I02x1g5xnATOp51kQnLPODfbkWhp9CKdFLjl/vUOpnWfQisKb.we', 'pending', 'account_holder', FALSE, 0, NULL, NULL),
    (3, 'paid@example.test', '$2a$12$DXu07VDrGSTsO84fCHvcg.AeH2vAIcr7MsmjLLFP/razAwZAu8gl2', 'active', 'account_holder', TRUE, 0, NULL, DATE_SUB(@now, INTERVAL 90 DAY)),
    (4, 'loginblocked@example.test', '$2a$12$mVT78Jt4Zb0TFratrgEQDOZ5hqbVy0rbYYEUmW.Vf0RyDY5V8y99G', 'active', 'account_holder', TRUE, 3, DATE_ADD(@now, INTERVAL 15 MINUTE), DATE_SUB(@now, INTERVAL 30 DAY)),
    (5, 'paymentblocked@example.test', '$2a$12$6oilXu5dWdTfQeVhB8Rroeip9Tec4rVm3lG/L1yB4vUl/tLkmOiQm', 'payment_blocked', 'account_holder', TRUE, 0, NULL, DATE_SUB(@now, INTERVAL 120 DAY)),
    (6, 'manager@example.test', '$2a$12$oh4nTmg/OMn00h16ZOfLLOTBlyAfj6DW2ZRglWGyU8cRt4QsExLBa', 'active', 'content_manager', TRUE, 0, NULL, NULL),
    (7, 'invited@example.test', '$2a$12$o1dBB2B8y8tfdXUcMIGAJevyxgnwBppysCz/kLw7DFAmveBrWqr32', 'active', 'account_holder', TRUE, 0, NULL, DATE_SUB(@now, INTERVAL 60 DAY)),
    (8, 'inviter@example.test', '$2a$12$8tq5EoBNCOdwcL4kKnteR.8PX5xOoQLlcaMtV70b6x17baxeAwham', 'active', 'account_holder', TRUE, 0, NULL, DATE_SUB(@now, INTERVAL 180 DAY)),
    (9, 'deactivated@example.test', '$2a$12$A3K7NpEONzUf2B5Z3tW1y.dNfN758qH5HxS/kAYEqMZYZpl5RDxXa', 'deactivated', 'account_holder', TRUE, 0, NULL, DATE_SUB(@now, INTERVAL 30 DAY)),
    (10, 'trialended@example.test', '$2a$12$sir/qOz6vxa/DQasPCTYU.vf4SIY9mWchFntIbgpKtPlp0vywgzhC', 'active', 'account_holder', TRUE, 0, NULL, DATE_SUB(@now, INTERVAL 2 DAY));

INSERT INTO verification_token (id, account_id, token_hash, purpose, expires_at, used_at)
VALUES
    (1, 2, '12240f5fecb974b242f37c5d6cea0e2b274022331467a6c120fc9c72f85e52d5', 'activation', DATE_ADD(@now, INTERVAL 1 DAY), NULL),
    (2, 3, '770497b33aa481e7fce79e23ad96bb166a88c02cea0efbe7479b76f54294e4de', 'password_reset', DATE_ADD(@now, INTERVAL 1 HOUR), NULL),
    (3, 10, '41902b1aa0113a23c4db56f79567823c35c9dcd70205ae0207855221699b0a06', 'password_reset', DATE_SUB(@now, INTERVAL 1 DAY), NULL);

INSERT INTO access_token (id, account_id, token_hash, issued_at, expires_at, revoked_at)
VALUES
    (1, 1, '836185b644362faaa37227884b8ffb196cdaf6b4fe54ab4b7964b002126ae725', @now, DATE_ADD(@now, INTERVAL 8 HOUR), NULL),
    (2, 3, 'e600ac9fcb7d48172b8a352e74d73b3dbfde37ab9ae1edfdb3f68401bee299fc', DATE_SUB(@now, INTERVAL 2 HOUR), DATE_ADD(@now, INTERVAL 6 HOUR), DATE_SUB(@now, INTERVAL 1 HOUR)),
    (3, 10, '6c2a0e6e5e66c501069679f7ced40c949951b3fb3d237303c7c0178ef248cd76', DATE_SUB(@now, INTERVAL 2 DAY), DATE_ADD(DATE_SUB(@now, INTERVAL 2 DAY), INTERVAL 8 HOUR), NULL);

INSERT INTO profile (id, account_id, age_classification_id, name, image_url)
VALUES
    (1, 1, 6, 'Main', NULL),
    (2, 1, 2, 'Kids', NULL),
    (3, 3, 6, 'Main', NULL),
    (4, 4, 6, 'Main', NULL),
    (5, 5, 6, 'Main', NULL),
    (6, 7, 6, 'Main', NULL),
    (7, 8, 6, 'Main', NULL),
    (8, 9, 6, 'Main', NULL),
    (9, 2, 6, 'Main', NULL),
    (10, 10, 6, 'Main', NULL);

INSERT INTO preference (id, profile_id, preferred_title_type, minimum_age_classification_id, maximum_age_classification_id)
VALUES
    (1, 1, 'all', 2, 4),
    (2, 2, 'all', NULL, 2),
    (3, 3, 'series', 3, 6),
    (4, 6, 'series', NULL, 4);

INSERT INTO preference_genre (id, preference_id, genre_id)
VALUES
    (1, 1, 2),
    (2, 2, 3),
    (3, 2, 2),
    (4, 3, 4),
    (5, 4, 2);

INSERT INTO preference_viewing_guide (id, preference_id, viewing_guide_id)
VALUES
    (1, 1, 3),
    (2, 2, 1),
    (3, 2, 2);

-- 3. films, series, seasons and episodes
-- Family Journey has two available seasons and one unavailable season

INSERT INTO title (id, age_classification_id, name, description, is_available)
VALUES
    (1, 2, 'Sunny Adventure', 'A light adventure for the family.', TRUE),
    (2, 5, 'Night Mystery', 'A mystery with frightening scenes.', TRUE),
    (3, 4, 'Family Journey', 'A family travels to a new place each season.', TRUE),
    (4, 4, 'Old Story', 'A film removed from the catalogue, kept for history.', FALSE),
    (5, 2, 'Short Stories', 'Short stories for younger viewers.', TRUE);

INSERT INTO film (id, title_id, duration_seconds)
VALUES
    (1, 1, 5400),
    (2, 2, 6600),
    (3, 4, 6000);

INSERT INTO series (id, title_id)
VALUES
    (1, 3),
    (2, 5);

INSERT INTO season (id, series_id, age_classification_id, season_number, is_available)
VALUES
    (1, 1, 3, 1, TRUE),
    (2, 1, 4, 2, TRUE),
    (3, 2, 2, 1, TRUE),
    (4, 1, 4, 3, FALSE);

INSERT INTO episode (id, season_id, age_classification_id, episode_number, name, description, duration_seconds, is_available)
VALUES
    (1, 1, 2, 1, 'First Stop', 'An episode of Family Journey.', 1500, TRUE),
    (2, 1, 3, 2, 'The Map', 'An episode of Family Journey.', 1800, TRUE),
    (3, 2, 3, 1, 'A New Place', 'An episode of Family Journey.', 1800, TRUE),
    (4, 2, 4, 2, 'Home Again', 'An episode of Family Journey.', 1800, TRUE),
    (5, 3, 2, 1, 'A Small Adventure', 'An episode of Short Stories.', 1200, TRUE),
    (6, 4, 3, 1, 'Hidden Chapter', 'An episode of Family Journey.', 1800, TRUE);

INSERT INTO title_genre (id, title_id, genre_id)
VALUES
    (1, 1, 2),
    (2, 1, 3),
    (3, 2, 5),
    (4, 3, 2),
    (5, 3, 4),
    (6, 4, 4),
    (7, 5, 3);

INSERT INTO title_viewing_guide (id, title_id, viewing_guide_id)
VALUES
    (1, 2, 1),
    (2, 2, 2),
    (3, 3, 2),
    (4, 4, 3);

INSERT INTO season_viewing_guide (id, season_id, viewing_guide_id)
VALUES
    (1, 1, 2),
    (2, 2, 2),
    (3, 4, 2);

INSERT INTO episode_viewing_guide (id, episode_id, viewing_guide_id)
VALUES
    (1, 2, 2),
    (2, 4, 1);

INSERT INTO title_quality (id, title_id, quality_id)
VALUES
    (1, 1, 1),
    (2, 1, 2),
    (3, 2, 1),
    (4, 2, 2),
    (5, 2, 3),
    (6, 3, 1),
    (7, 3, 2),
    (8, 4, 1),
    (9, 5, 1);

INSERT INTO season_quality (id, season_id, quality_id)
VALUES
    (1, 1, 1),
    (2, 1, 2),
    (3, 2, 1),
    (4, 2, 2),
    (5, 3, 1),
    (6, 4, 1),
    (7, 4, 2);

INSERT INTO episode_quality (id, episode_id, quality_id)
VALUES
    (1, 1, 1),
    (2, 1, 2),
    (3, 2, 1),
    (4, 2, 2),
    (5, 3, 1),
    (6, 3, 2),
    (7, 4, 1),
    (8, 4, 2),
    (9, 5, 1),
    (10, 6, 1),
    (11, 6, 2);

-- 4. plans and payments
-- trial rows have no paid plan
-- the trial expiry is stored in account.trial_ends_at

INSERT INTO subscription_type (id, maximum_quality_id, name, monthly_price)
VALUES
    (1, 1, 'SD', 7.99),
    (2, 2, 'HD', 10.99),
    (3, 3, 'UHD', 13.99);

INSERT INTO subscription (id, account_id, subscription_type_id, started_at,ended_at)
VALUES
    -- existing paid subscriptions, their ids stay the same
    (1, 3, 2, DATE_SUB(@now, INTERVAL 60 DAY), NULL),
    (2, 5, 1, DATE_SUB(@now, INTERVAL 90 DAY), NULL),
    (3, 7, 2, @discount_start, NULL),
    (4, 8, 3, DATE_SUB(@now, INTERVAL 150 DAY), NULL),
    (5, 3, 1, DATE_SUB(@now, INTERVAL 120 DAY),
     DATE_SUB(@now, INTERVAL 60 DAY)),

    -- trial@example.test started 2 days ago and has 5 days left
    (6, 1, NULL, DATE_SUB(@now, INTERVAL 2 DAY), NULL),

    -- trialended@example.test had a 7-day trial that ended 2 days ago
    (7, 10, NULL, DATE_SUB(@now, INTERVAL 9 DAY),
     DATE_SUB(@now, INTERVAL 2 DAY));

INSERT INTO payment (id, subscription_id, billing_period_start, payment_date, amount, discount_amount, status, failed_at)
VALUES
    (1, 1, DATE_SUB(@month_start, INTERVAL 1 MONTH), DATE_SUB(@month_start, INTERVAL 1 MONTH), 10.99, 0, 'paid', NULL),
    (2, 1, @month_start, @today, 10.99, 0, 'open', NULL),
    (3, 2, DATE_SUB(@month_start, INTERVAL 1 MONTH), DATE_SUB(@today, INTERVAL 20 DAY), 7.99, 0, 'failed', DATE_SUB(@now, INTERVAL 20 DAY)),
    (4, 3, @discount_start, @discount_start, 10.99, 2, 'paid', NULL),
    (5, 3, @month_start, @month_start, 10.99, 2, 'paid', NULL),
    (6, 4, @month_start, @month_start, 13.99, 2, 'paid', NULL),
    (7, 5, DATE_SUB(@month_start, INTERVAL 2 MONTH), DATE_SUB(@month_start, INTERVAL 2 MONTH), 7.99, 0, 'paid', NULL);

-- 5. invitations and the discount for both accounts
-- the two discount rows use the same three-month period and EUR 2.00 amount

INSERT INTO invitation (id, inviter_account_id, invitee_account_id, token_hash, status)
VALUES
    (1, 3, NULL, '475bf25145dca6c409559ed7dbd9b9f87c5191b61206b080212b5aabd1487127', 'pending'),
    (2, 3, 10, 'dd0e49376c0da55294de165a5776642c091ae112a810a8d371a07f62722cd175', 'accepted'),
    (3, 8, 7, '23b9d490f18b986ec44924df74e212b8b28e370b8ec3241d1b65fe156e9e0b77', 'rewarded'),
    (4, 3, NULL, '3ccc0fe38bcd84c68b848aa9f61ca0c4bf8ac6b1b26544d540c25aa6fc80e57c', 'expired'),
    (5, 8, NULL, '7166e14622248f255ce6ca4f16f806668d61d9b30a4d828b8e02e6ad301a5c11', 'revoked');

INSERT INTO invitation_discount (id, invitation_id, account_id, starts_at, ends_at, monthly_amount)
VALUES
    (1, 3, 8, @discount_start, @discount_end, 2.0),
    (2, 3, 7, @discount_start, @discount_end, 2.0);

-- 6. saved titles before viewing history is added
-- some of these entries are removed by the triggers below

INSERT INTO watch_list (id, profile_id, title_id, added_at)
VALUES
    (1, 1, 1, DATE_SUB(@now, INTERVAL 10 DAY)),
    (2, 1, 3, DATE_SUB(@now, INTERVAL 10 DAY)),
    (3, 2, 1, DATE_SUB(@now, INTERVAL 10 DAY)),
    (4, 2, 5, DATE_SUB(@now, INTERVAL 10 DAY)),
    (5, 3, 1, DATE_SUB(@now, INTERVAL 10 DAY)),
    (6, 3, 2, DATE_SUB(@now, INTERVAL 10 DAY)),
    (7, 3, 3, DATE_SUB(@now, INTERVAL 10 DAY)),
    (8, 6, 3, DATE_SUB(@now, INTERVAL 10 DAY)),
    (9, 7, 1, DATE_SUB(@now, INTERVAL 10 DAY)),
    (10, 7, 2, DATE_SUB(@now, INTERVAL 10 DAY)),
    (11, 10, 5, DATE_SUB(@now, INTERVAL 10 DAY));

-- 7. viewing history
-- completed films and fully watched series are removed from the watch list
-- partially watched titles stay on it, other profiles keep their own entries

INSERT INTO viewing_session (id, profile_id, film_id, episode_id, quality_id, started_at, watched_seconds, last_position_seconds, is_completed, auto_continued)
VALUES
    (1, 1, 1, NULL, 2, DATE_SUB(@now, INTERVAL 1 DAY), 600, 600, FALSE, FALSE),
    (2, 2, 1, NULL, 1, DATE_SUB(@now, INTERVAL 1 DAY), 900, 900, FALSE, FALSE),
    (3, 3, 1, NULL, 2, DATE_SUB(@now, INTERVAL 1 DAY), 5400, 5400, TRUE, FALSE),
    (4, 3, NULL, 1, 2, DATE_SUB(@now, INTERVAL 1 DAY), 1500, 1500, TRUE, FALSE),
    (5, 3, NULL, 2, 2, DATE_SUB(@now, INTERVAL 1 DAY), 1800, 1800, TRUE, TRUE),
    (6, 3, NULL, 3, 2, DATE_SUB(@now, INTERVAL 1 DAY), 1800, 1800, TRUE, TRUE),
    (7, 3, NULL, 4, 2, DATE_SUB(@now, INTERVAL 1 DAY), 1800, 1800, TRUE, TRUE),
    (8, 6, NULL, 1, 2, DATE_SUB(@now, INTERVAL 1 DAY), 1500, 1500, TRUE, FALSE),
    (9, 6, NULL, 2, 2, DATE_SUB(@now, INTERVAL 1 DAY), 1800, 1800, TRUE, TRUE),
    (10, 6, NULL, 3, 2, DATE_SUB(@now, INTERVAL 1 DAY), 400, 400, FALSE, TRUE),
    (11, 7, 2, NULL, 3, DATE_SUB(@now, INTERVAL 1 DAY), 6600, 6600, TRUE, FALSE),
    (12, 3, 3, NULL, 1, DATE_SUB(@now, INTERVAL 1 DAY), 1200, 1200, FALSE, FALSE),
    (13, 2, NULL, 5, 1, DATE_SUB(@now, INTERVAL 1 DAY), 1200, 1200, TRUE, FALSE),
    (14, 1, NULL, 1, 2, DATE_SUB(@now, INTERVAL 1 DAY), 200, 200, FALSE, FALSE);

COMMIT;
