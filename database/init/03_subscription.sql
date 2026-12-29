-- subscription views and procedures for streamflix
-- run this after 01_schema.sql
-- a view reads the data, it does not create subscription rows

USE streamflix;

-- shows trial and paid subscriptions, including old ones
CREATE OR REPLACE VIEW v_api_subscription AS
SELECT
    subscription.id,
    subscription.account_id,
    subscription.subscription_type_id,
    subscription_type.name AS plan,

    -- no paid plan means trial
    -- paid subscriptions are active until they have an end date
    CASE
        WHEN subscription.ended_at IS NOT NULL THEN 'CANCELLED'
        WHEN subscription.subscription_type_id IS NULL THEN 'TRIAL'
        ELSE 'ACTIVE'
        END AS status,

    -- only trial rows show the trial expiry
    CASE
        WHEN subscription.subscription_type_id IS NULL
            THEN account.trial_ends_at
        ELSE NULL
        END AS trial_ends_at,

    subscription.started_at,
    subscription.ended_at,

    -- the trial allows HD at most
    CASE
        WHEN subscription.subscription_type_id IS NULL THEN 'HD'
        ELSE quality.name
        END AS maximum_quality,

    -- shows the discount that applies to the current paid subscription
    invitation_discount.monthly_amount AS discount_amount,
    invitation_discount.ends_at AS discount_ends_at

FROM subscription
         JOIN account
              ON subscription.account_id = account.id

-- LEFT JOIN keeps trial rows because they have no paid plan
         LEFT JOIN subscription_type
                   ON subscription.subscription_type_id = subscription_type.id

         LEFT JOIN quality
                   ON subscription_type.maximum_quality_id = quality.id

         LEFT JOIN invitation_discount
                   ON invitation_discount.account_id = subscription.account_id
                       AND subscription.subscription_type_id IS NOT NULL
                       AND subscription.ended_at IS NULL
                       AND invitation_discount.starts_at <= UTC_TIMESTAMP()
                       AND invitation_discount.ends_at > UTC_TIMESTAMP();

-- shows the available subscription plans, their price and quality rank
CREATE OR REPLACE VIEW v_api_plan AS
SELECT
    subscription_type.id,
    subscription_type.name AS plan,
    quality.quality_rank AS max_quality_rank,
    subscription_type.monthly_price
FROM subscription_type
JOIN quality
    ON subscription_type.maximum_quality_id = quality.id;

-- cancels a subscription belonging to the logged-in account
DELIMITER //

CREATE PROCEDURE sp_cancel_subscription(
    IN p_account_id INT,
    IN p_subscription_id INT
)
BEGIN
    DECLARE v_subscription_id INT DEFAULT NULL;
    DECLARE v_ended_at DATETIME;

    -- undo the changes if something fails
    DECLARE EXIT HANDLER FOR SQLEXCEPTION
BEGIN
ROLLBACK;
RESIGNAL;
END;

START TRANSACTION;

-- lock the row so it cannot change during this transaction
SELECT id, ended_at
INTO v_subscription_id, v_ended_at
FROM subscription
WHERE id = p_subscription_id
  AND account_id = p_account_id
    FOR UPDATE;

-- another account's subscription also returns not found
IF v_subscription_id IS NULL THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'NOT_FOUND';
END IF;

    IF v_ended_at IS NOT NULL THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'CONFLICT';
END IF;

    -- keep the subscription for history
UPDATE subscription
SET ended_at = UTC_TIMESTAMP()
WHERE id = v_subscription_id;

COMMIT;
END //

DELIMITER ;

-- changes the paid plan and keeps the previous period for history
DELIMITER //

CREATE PROCEDURE sp_change_subscription(
    IN p_account_id INT,
    IN p_subscription_id INT,
    IN p_plan VARCHAR(100)
)
BEGIN
    DECLARE v_plan_id INT DEFAULT NULL;
    DECLARE v_subscription_id INT DEFAULT NULL;
    DECLARE v_current_plan_id INT;
    DECLARE v_ended_at DATETIME;
    DECLARE v_changed_at DATETIME;
    DECLARE v_new_subscription_id INT;

    -- undo all changes if something fails
    DECLARE EXIT HANDLER FOR SQLEXCEPTION
    BEGIN
        ROLLBACK;
        RESIGNAL;
    END;

    START TRANSACTION;

    -- find the selected plan
    SELECT id
    INTO v_plan_id
    FROM subscription_type
    WHERE name = p_plan;

    IF v_plan_id IS NULL THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'BAD_REQUEST: Plan must be SD, HD or UHD';
    END IF;

    -- find and lock the account's subscription
    SELECT id, subscription_type_id, ended_at
    INTO v_subscription_id, v_current_plan_id, v_ended_at
    FROM subscription
    WHERE id = p_subscription_id
        AND account_id = p_account_id
    FOR UPDATE;

    IF v_subscription_id IS NULL THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'NOT_FOUND';
    END IF;

    -- only an open paid subscription can change plan
    -- a trial uses the take-out procedure to become a paid subscription
    IF v_ended_at IS NOT NULL OR v_current_plan_id IS NULL THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'CONFLICT: Only an open paid subscription can change plan';
    END IF;

    IF v_current_plan_id = v_plan_id THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'CONFLICT: The selected plan is already active';
    END IF;

    -- both periods meet at the same time
    SET v_changed_at = UTC_TIMESTAMP();

    UPDATE subscription
    SET ended_at = v_changed_at
    WHERE id = v_subscription_id;

    INSERT INTO subscription (
        account_id,
        subscription_type_id,
        started_at,
        ended_at
    )
    VALUES (
        p_account_id,
        v_plan_id,
        v_changed_at,
        NULL
    );

    -- get the id created for the new period
    SET v_new_subscription_id = LAST_INSERT_ID();

    COMMIT;

    -- return the new subscription
    SELECT *
    FROM v_api_subscription
    WHERE id = v_new_subscription_id;
END //

DELIMITER ;

    -- takes out a paid subscription and activates an invitation discount if eligible
DELIMITER //

CREATE PROCEDURE sp_take_out_subscription(
    IN p_account_id INT,
    IN p_plan VARCHAR(100)
)
BEGIN
    DECLARE v_plan_id INT DEFAULT NULL;
    DECLARE v_open_subscription_id INT DEFAULT NULL;
    DECLARE v_open_plan_id INT DEFAULT NULL;
    DECLARE v_now DATETIME;
    DECLARE v_new_subscription_id INT;
    DECLARE v_invitation_id INT DEFAULT NULL;
    DECLARE v_inviter_account_id INT DEFAULT NULL;
    DECLARE v_existing_discounts INT DEFAULT 0;

    -- ignore empty SELECT INTO results (for example, no open trial or no invitation)
    DECLARE CONTINUE HANDLER FOR NOT FOUND BEGIN END;

    -- undo all changes if something fails
    DECLARE EXIT HANDLER FOR SQLEXCEPTION
BEGIN
ROLLBACK;
RESIGNAL;
END;

START TRANSACTION;

-- find the selected plan
SELECT id
INTO v_plan_id
FROM subscription_type
WHERE name = p_plan;

IF v_plan_id IS NULL THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'BAD_REQUEST: Plan must be SD, HD or UHD';
END IF;

    -- check if the account already has an open subscription (trial or paid)
SELECT id, subscription_type_id
INTO v_open_subscription_id, v_open_plan_id
FROM subscription
WHERE account_id = p_account_id
  AND ended_at IS NULL
    FOR UPDATE;

-- reject if a paid subscription is already active
IF v_open_subscription_id IS NOT NULL AND v_open_plan_id IS NOT NULL THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'CONFLICT: A paid subscription is already active';
END IF;

    SET v_now = UTC_TIMESTAMP();

    -- close an open trial before starting the paid subscription
    IF v_open_subscription_id IS NOT NULL THEN
UPDATE subscription
SET ended_at = v_now
WHERE id = v_open_subscription_id;
END IF;

    -- create the new paid subscription
INSERT INTO subscription (
    account_id,
    subscription_type_id,
    started_at,
    ended_at
)
VALUES (
           p_account_id,
           v_plan_id,
           v_now,
           NULL
       );

SET v_new_subscription_id = LAST_INSERT_ID();

    -- check if this account accepted an invitation that has not been rewarded yet
SELECT id, inviter_account_id
INTO v_invitation_id, v_inviter_account_id
FROM invitation
WHERE invitee_account_id = p_account_id
  AND status = 'accepted'
    FOR UPDATE;

IF v_invitation_id IS NOT NULL THEN
        -- each account can only receive an invitation discount once
SELECT COUNT(*)
INTO v_existing_discounts
FROM invitation_discount
WHERE account_id IN (p_account_id, v_inviter_account_id);

IF v_existing_discounts = 0 THEN
            INSERT INTO invitation_discount (
                invitation_id,
                account_id,
                starts_at,
                ends_at,
                monthly_amount
            )
            VALUES
                (v_invitation_id, p_account_id, v_now, DATE_ADD(v_now, INTERVAL 3 MONTH), 2.00),
                (v_invitation_id, v_inviter_account_id, v_now, DATE_ADD(v_now, INTERVAL 3 MONTH), 2.00);

UPDATE invitation
SET status = 'rewarded'
WHERE id = v_invitation_id;
END IF;
END IF;

COMMIT;

-- return the new subscription (including the new discount, if applied)
SELECT *
FROM v_api_subscription
WHERE id = v_new_subscription_id;
END //

DELIMITER ;

-- the api can read the view and call the subscription procedures
GRANT SELECT ON streamflix.v_api_subscription
    TO 'api_user_account'@'%';

GRANT EXECUTE ON PROCEDURE streamflix.sp_cancel_subscription
TO 'api_user_account'@'%';

GRANT EXECUTE ON PROCEDURE streamflix.sp_change_subscription
TO 'api_user_account'@'%';

GRANT SELECT ON streamflix.v_api_plan
    TO 'api_user_account'@'%';

GRANT EXECUTE ON PROCEDURE streamflix.sp_take_out_subscription
TO 'api_user_account'@'%';