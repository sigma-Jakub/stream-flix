package com.streamflix.api.subscription;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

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
                this::mapSubscription,
                accountId,
                subscriptionId,
                plan
        );
    }

    // takes out a paid subscription and returns the new subscription from the procedure
    public SubscriptionResponse takeOutSubscription(int accountId, String plan)
    {
        return this.jdbcTemplate.queryForObject(
                "CALL sp_take_out_subscription(?, ?)",
                this::mapSubscription,
                accountId,
                plan
        );
    }

    // lists one page of subscriptions for the logged-in account
    public List<SubscriptionResponse> findByAccountId(int accountId, int page, int size)
    {
        String sql = """
                SELECT id, plan, status, trial_ends_at, discount_amount, discount_ends_at
                FROM v_api_subscription
                WHERE account_id = ?
                ORDER BY started_at DESC, id DESC
                LIMIT ? OFFSET ?
                """;

        return this.jdbcTemplate.query(sql, this::mapSubscription, accountId, size, (long) page * size);
    }

    // counts all subscriptions for the logged-in account (for pagination)
    public int countByAccountId(int accountId)
    {
        Integer count = this.jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM v_api_subscription WHERE account_id = ?",
                Integer.class,
                accountId
        );

        return count != null ? count : 0;
    }

    // finds one subscription belonging to the logged-in account
    public Optional<SubscriptionResponse> findById(int accountId, int subscriptionId)
    {
        String sql = """
                SELECT id, plan, status, trial_ends_at, discount_amount, discount_ends_at
                FROM v_api_subscription
                WHERE account_id = ? AND id = ?
                """;

        List<SubscriptionResponse> results = this.jdbcTemplate.query(
                sql,
                this::mapSubscription,
                accountId,
                subscriptionId
        );

        if (results.isEmpty())
        {
            return Optional.empty();
        }

        return Optional.of(results.get(0));
    }

    // lists one page of available subscription plans
    public List<PlanResponse> findPlans(int page, int size)
    {
        String sql = """
                SELECT plan, max_quality_rank, monthly_price
                FROM v_api_plan
                ORDER BY max_quality_rank ASC
                LIMIT ? OFFSET ?
                """;

        return this.jdbcTemplate.query(sql, this::mapPlan, size, (long) page * size);
    }

    // counts all available subscription plans (for pagination)
    public int countPlans()
    {
        Integer count = this.jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM v_api_plan",
                Integer.class
        );

        if (count == null)
        {
            return 0;
        }

        return count;
    }

    // maps one row from v_api_plan to a PlanResponse
    private PlanResponse mapPlan(ResultSet resultSet, int rowNumber) throws SQLException
    {
        String plan = resultSet.getString("plan");
        int maxRank = resultSet.getInt("max_quality_rank");
        BigDecimal monthlyPrice = resultSet.getBigDecimal("monthly_price");

        List<String> qualities;

        if (maxRank == 1)
        {
            qualities = List.of("SD");
        }
        else if (maxRank == 2)
        {
            qualities = List.of("SD", "HD");
        }
        else
        {
            qualities = List.of("SD", "HD", "UHD");
        }

        return new PlanResponse(plan, qualities, monthlyPrice, "EUR");
    }

    // maps one row from v_api_subscription to a SubscriptionResponse
    private SubscriptionResponse mapSubscription(ResultSet resultSet, int rowNumber) throws SQLException
    {
        Instant trialEndsAt = null;
        LocalDateTime trialEnd = resultSet.getObject("trial_ends_at", LocalDateTime.class);

        if (trialEnd != null)
        {
            trialEndsAt = trialEnd.toInstant(ZoneOffset.UTC);
        }

        SubscriptionDiscount discount = null;
        BigDecimal discountAmount = resultSet.getBigDecimal("discount_amount");

        if (discountAmount != null)
        {
            LocalDateTime discountEnd = resultSet.getObject("discount_ends_at", LocalDateTime.class);
            discount = new SubscriptionDiscount(discountAmount, discountEnd.toLocalDate());
        }

        return new SubscriptionResponse(
                resultSet.getInt("id"),
                resultSet.getString("plan"),
                resultSet.getString("status"),
                trialEndsAt,
                discount
        );
    }
}

