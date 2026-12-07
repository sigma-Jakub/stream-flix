package com.streamflix.api.auth;

import tools.jackson.dataformat.xml.annotation.JacksonXmlRootElement;

@JacksonXmlRootElement(localName = "token")
public record Token(String accessToken, String tokenType, int expiresIn, String role)
{
}
