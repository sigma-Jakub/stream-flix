package com.streamflix.api.profile;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import tools.jackson.dataformat.xml.annotation.JacksonXmlRootElement;

@JacksonXmlRootElement(localName = "profile")
public record ProfileInput(
        @NotBlank @Size(max = 100) String name,
        @Positive int ageClassificationId,
        @Size(max = 2048) @Pattern(regexp = "(?i)(https?://[^/\\s]+|/(?!/))[^\\s]*") String imageUrl)
{
}
