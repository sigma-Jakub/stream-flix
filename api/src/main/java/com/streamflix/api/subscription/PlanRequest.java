package com.streamflix.api.subscription;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

import tools.jackson.dataformat.xml.annotation.JacksonXmlRootElement;

@JacksonXmlRootElement(localName = "planRequest")
public class PlanRequest
{
    @NotBlank(message = "Plan is required")
    @Pattern(
            regexp = "SD|HD|UHD",
            message = "Plan must be SD, HD or UHD"
    )
    private String plan;

    public String getPlan()
    {
        return this.plan;
    }

    public void setPlan(String plan)
    {
        this.plan = plan;
    }
}
