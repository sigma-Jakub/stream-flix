package com.streamflix.api.profile;

import com.fasterxml.jackson.annotation.JsonInclude;

public record Profile(int id, String name, int ageClassificationId,
                      @JsonInclude(JsonInclude.Include.NON_NULL) String imageUrl)
{
}
