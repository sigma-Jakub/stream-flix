package com.streamflix.api.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import tools.jackson.dataformat.xml.annotation.JacksonXmlRootElement;

@JacksonXmlRootElement(localName = "login")
public record LoginRequest(@NotBlank @Email String email, @NotBlank String password)
{
}
