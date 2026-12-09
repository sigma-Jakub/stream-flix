package com.streamflix.api.subscription;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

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

    // changes the plan and reads the new subscription returned by the procedure
    public SubscriptionResponse changeSubscription(int accountId, int subscriptionId, String plan)
    {
        return this.jdbcTemplate.queryForObject(
                "CALL sp_change_subscription(?, ?, ?)",
                (resultSet, rowNumber) ->
                {
                    // read the trial expiry, if this row has one
                    Instant trialEndsAt = null;
                    LocalDateTime trialEnd = resultSet.getObject(
                            "trial_ends_at",
                            LocalDateTime.class
                    );

                    if (trialEnd != null)
                    {
                        trialEndsAt = trialEnd.toInstant(ZoneOffset.UTC);
                    }

                    // read the discount, if one applies
                    SubscriptionDiscount discount = null;
                    BigDecimal discountAmount = resultSet.getBigDecimal(
                            "discount_amount"
                    );

                    if (discountAmount != null)
                    {
                        LocalDateTime discountEnd = resultSet.getObject(
                                "discount_ends_at",
                                LocalDateTime.class
                        );

                        discount = new SubscriptionDiscount(
                                discountAmount,
                                discountEnd.toLocalDate()
                        );
                    }

                    return new SubscriptionResponse(
                            resultSet.getInt("id"),
                            resultSet.getString("plan"),
                            resultSet.getString("status"),
                            trialEndsAt,
                            discount
                    );
                },
                accountId,
                subscriptionId,
                plan
        );
    }
}

