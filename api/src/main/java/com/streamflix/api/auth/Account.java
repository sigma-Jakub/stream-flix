package com.streamflix.api.auth;

import tools.jackson.dataformat.xml.annotation.JacksonXmlRootElement;

@JacksonXmlRootElement(localName = "account")
public record Account(int id, String email, boolean activated)
{
}
