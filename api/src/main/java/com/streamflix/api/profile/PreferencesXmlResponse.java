package com.streamflix.api.profile;

import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;
import tools.jackson.dataformat.xml.annotation.JacksonXmlElementWrapper;
import tools.jackson.dataformat.xml.annotation.JacksonXmlRootElement;

import java.util.List;

// OpenAPI calls the children of BOTH arrays <item>. Giving two record fields
// that same XML name confuses Jackson, so give each list its own wrapper.
@ControllerAdvice(assignableTypes = ProfileController.class)
public class PreferencesXmlResponse implements ResponseBodyAdvice<Object>
{
    public record IdList(@JacksonXmlElementWrapper(useWrapping = false) List<Integer> item) {}

    @JacksonXmlRootElement(localName = "preferences")
    public record XmlPreferences(IdList genreIds, String contentType, int minAgeClassificationId,
                                 int maxAgeClassificationId, IdList excludedGuidelineIds) {}

    @Override
    public boolean supports(MethodParameter method, Class<? extends HttpMessageConverter<?>> converter)
    {
        return method.getParameterType() == Preferences.class;
    }

    @Override
    public Object beforeBodyWrite(Object body, MethodParameter method, MediaType type,
                                   Class<? extends HttpMessageConverter<?>> converter,
                                   ServerHttpRequest request, ServerHttpResponse response)
    {
        if (body instanceof Preferences pref && MediaType.APPLICATION_XML.isCompatibleWith(type))
        {
            return new XmlPreferences(new IdList(pref.genreIds()), pref.contentType(),
                    pref.minAgeClassificationId(), pref.maxAgeClassificationId(),
                    new IdList(pref.excludedGuidelineIds()));
        }
        return body;
    }
}
