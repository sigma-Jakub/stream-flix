package com.streamflix.api.profile;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import tools.jackson.dataformat.xml.annotation.JacksonXmlElementWrapper;
import tools.jackson.dataformat.xml.annotation.JacksonXmlRootElement;

import java.util.List;

@JacksonXmlRootElement(localName = "preferences")
public record Preferences(
        @JacksonXmlElementWrapper(localName = "genreIds")
        @NotNull List<@NotNull @Positive Integer> genreIds,
        @NotNull @Pattern(regexp = "ALL|FILM|SERIES") String contentType,
        @Positive int minAgeClassificationId,
        @Positive int maxAgeClassificationId,
        @JacksonXmlElementWrapper(localName = "excludedGuidelineIds")
        @NotNull List<@NotNull @Positive Integer> excludedGuidelineIds)
{
}
