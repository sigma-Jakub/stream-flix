package com.streamflix.api.subscription;

import tools.jackson.dataformat.xml.annotation.JacksonXmlElementWrapper;
import tools.jackson.dataformat.xml.annotation.JacksonXmlProperty;
import tools.jackson.dataformat.xml.annotation.JacksonXmlRootElement;

import java.math.BigDecimal;
import java.util.List;

@JacksonXmlRootElement(localName = "plan")
public class PlanResponse
{
    private final String plan;

    @JacksonXmlElementWrapper(localName = "qualities")
    @JacksonXmlProperty(localName = "item")
    private final List<String> qualities;

    private final BigDecimal monthlyPrice;
    private final String currency;

    public PlanResponse(
            String plan,
            List<String> qualities,
            BigDecimal monthlyPrice,
            String currency
    )
    {
        this.plan = plan;
        this.qualities = qualities;
        this.monthlyPrice = monthlyPrice;
        this.currency = currency;
    }

    public String getPlan()
    {
        return this.plan;
    }

    public List<String> getQualities()
    {
        return this.qualities;
    }

    public BigDecimal getMonthlyPrice()
    {
        return this.monthlyPrice;
    }

    public String getCurrency()
    {
        return this.currency;
    }
}
