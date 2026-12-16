package com.streamflix.api.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import tools.jackson.dataformat.xml.annotation.JacksonXmlRootElement;

@JacksonXmlRootElement(localName = "registration")
public record RegistrationRequest(@NotBlank @Email String email, @NotBlank @Size(min = 8, max = 72) String password)
{
}
