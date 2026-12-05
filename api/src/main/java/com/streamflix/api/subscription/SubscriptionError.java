package com.streamflix.api.subscription;

import java.time.Instant;

import org.springframework.http.HttpStatus;
import tools.jackson.dataformat.xml.annotation.JacksonXmlRootElement;

@JacksonXmlRootElement(localName = "error")
public class SubscriptionError
{
    public String timestamp;
    public int status;
    public String error;
    public String message;
    public String path;

    public SubscriptionError(HttpStatus httpStatus, String message, String path)
    {
        this.timestamp = Instant.now().toString();
        this.status = httpStatus.value();
        this.error = httpStatus.getReasonPhrase();
        this.message = message;
        this.path = path;
    }
}