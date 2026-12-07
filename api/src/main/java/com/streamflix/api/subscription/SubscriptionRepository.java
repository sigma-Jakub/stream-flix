package com.streamflix.api.subscription;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class SubscriptionRepository
{
    private final JdbcTemplate jdbcTemplate;

    public SubscriptionRepository(JdbcTemplate jdbcTemplate)
    {
        this.jdbcTemplate = jdbcTemplate;
    }

    // calls the procedure to cancel this account's subscription
    public void cancelSubscription(int accountId, int subscriptionId)
    {
        jdbcTemplate.update("CALL sp_cancel_subscription(?, ?)", accountId, subscriptionId);
    }
}

