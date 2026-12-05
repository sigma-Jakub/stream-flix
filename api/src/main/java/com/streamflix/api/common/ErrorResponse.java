package com.streamflix.api.common;

import tools.jackson.dataformat.xml.annotation.JacksonXmlElementWrapper;
import tools.jackson.dataformat.xml.annotation.JacksonXmlProperty;
import tools.jackson.dataformat.xml.annotation.JacksonXmlRootElement;

import java.time.Instant;
import java.util.List;

@JacksonXmlRootElement(localName = "error")
public record ErrorResponse(Instant timestamp, int status, String error, String message, String path,
                            @JacksonXmlElementWrapper(localName = "details") @JacksonXmlProperty(localName = "item") List<ErrorDetail> details)
{
}
