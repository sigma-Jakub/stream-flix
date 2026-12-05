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
        WHEN subscription.subscription_type_id IS NULL THEN 'TRIAL'
        WHEN subscription.ended_at IS NULL THEN 'ACTIVE'
        ELSE 'CANCELLED'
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


-- the api can read this view
GRANT SELECT ON streamflix.v_api_subscription
    TO 'api_user_account'@'%';