package com.streamflix.api.common;

import tools.jackson.dataformat.xml.annotation.JacksonXmlElementWrapper;
import tools.jackson.dataformat.xml.annotation.JacksonXmlProperty;
import tools.jackson.dataformat.xml.annotation.JacksonXmlRootElement;

import java.util.List;

@JacksonXmlRootElement(localName = "page")
public record Page<T>(
        @JacksonXmlElementWrapper(localName = "content") @JacksonXmlProperty(localName = "item") List<T> content,
        int page, int size, int totalElements, int totalPages)
{
    public static <T> Page<T> of(List<T> content, int page, int size, int totalElements)
    {
        int totalPages = (int) Math.ceil((double) totalElements / size);

        return new Page<>(content, page, size, totalElements, totalPages);
    }
}
