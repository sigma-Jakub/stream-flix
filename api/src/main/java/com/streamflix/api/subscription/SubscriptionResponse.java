package com.streamflix.api.subscription;

import java.time.Instant;

import com.fasterxml.jackson.annotation.JsonInclude;
import tools.jackson.dataformat.xml.annotation.JacksonXmlRootElement;

@JsonInclude(JsonInclude.Include.NON_NULL)
@JacksonXmlRootElement(localName = "subscription")
public class SubscriptionResponse
{
    private final int id;
    private final String plan;
    private final String status;
    private final Instant trialEndsAt;
    private final SubscriptionDiscount discount;

    public SubscriptionResponse(
            int id,
            String plan,
            String status,
            Instant trialEndsAt,
            SubscriptionDiscount discount
    )
    {
        this.id = id;
        this.plan = plan;
        this.status = status;
        this.trialEndsAt = trialEndsAt;
        this.discount = discount;
    }

    public int getId()
    {
        return this.id;
    }

    public String getPlan()
    {
        return this.plan;
    }

    public String getStatus()
    {
        return this.status;
    }

    public Instant getTrialEndsAt()
    {
        return this.trialEndsAt;
    }

    public SubscriptionDiscount getDiscount()
    {
        return this.discount;
    }
}
