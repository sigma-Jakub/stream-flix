package com.streamflix.api.subscription;

import java.math.BigDecimal;
import java.time.LocalDate;

public class SubscriptionDiscount
{
    private final BigDecimal amount;
    private final LocalDate validUntil;

    public SubscriptionDiscount(BigDecimal amount, LocalDate validUntil)
    {
        this.amount = amount;
        this.validUntil = validUntil;
    }

    public BigDecimal getAmount()
    {
        return this.amount;
    }

    public LocalDate getValidUntil()
    {
        return this.validUntil;
    }
}
