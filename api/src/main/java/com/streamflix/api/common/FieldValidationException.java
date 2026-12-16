package com.streamflix.api.common;

public class FieldValidationException extends RuntimeException
{
    private final String field;
    private final String issue;

    public FieldValidationException(String field, String issue, String message)
    {
        super(message);
        this.field = field;
        this.issue = issue;
    }

    public String getField()
    {
        return this.field;
    }

    public String getIssue()
    {
        return this.issue;
    }
}
