package com.streamflix.api.common;

import jakarta.servlet.http.HttpServletRequest;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler
{
    private static final Logger LOGGER = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpectedException(Exception ex, HttpServletRequest request)
    {
        LOGGER.error("Unexpected error on {}", request.getRequestURI(), ex);

        HttpStatus status = HttpStatus.INTERNAL_SERVER_ERROR;

        return ResponseEntity.status(status)
                .body(this.buildErrorResponse(status, "An unexpected error occurred.", request.getRequestURI(), List.of()));
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ErrorResponse> handleAuthenticationException(AuthenticationException ex, HttpServletRequest request)
    {
        HttpStatus status = HttpStatus.UNAUTHORIZED;

        return ResponseEntity.status(status)
                .body(this.buildErrorResponse(status, "Authentication is required.", request.getRequestURI(), List.of()));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccessDeniedException(AccessDeniedException ex, HttpServletRequest request)
    {
        HttpStatus status = HttpStatus.FORBIDDEN;

        return ResponseEntity.status(status)
                .body(this.buildErrorResponse(status, "You do not have permission to do this.", request.getRequestURI(), List.of()));
    }

    @Override
    protected @Nullable ResponseEntity<Object> handleHandlerMethodValidationException(HandlerMethodValidationException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request)
    {
        List<ErrorDetail> details = new ArrayList<>();

        for (ParameterValidationResult result : ex.getParameterValidationResults())
        {
            String field = this.getParameterName(result);

            for (MessageSourceResolvable error : result.getResolvableErrors())
            {
                details.add(new ErrorDetail(field, error.getDefaultMessage()));
            }
        }

        ErrorResponse body = this.buildErrorResponse(status, "Validation failed.", this.getPath(request), details);

        return ResponseEntity.status(status).headers(headers).body(body);
    }

    @Override
    protected @Nullable ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request)
    {
        List<ErrorDetail> details = new ArrayList<>();

        for (FieldError error : ex.getBindingResult().getFieldErrors())
        {
            details.add(new ErrorDetail(error.getField(), error.getDefaultMessage()));
        }

        ErrorResponse body = this.buildErrorResponse(status, "Validation failed.", this.getPath(request), details);

        return ResponseEntity.status(status).headers(headers).body(body);
    }

    @Override
    protected @Nullable ResponseEntity<Object> handleTypeMismatch(TypeMismatchException ex, HttpHeaders headers,
            HttpStatusCode status, WebRequest request)
    {
        String field = ex.getPropertyName();
        String issue = "must be of type " + (ex.getRequiredType() == null ? "unknown" : ex.getRequiredType().getSimpleName());
        ErrorResponse body = this.buildErrorResponse(status, "Validation failed.", this.getPath(request),
                List.of(new ErrorDetail(field, issue)));

        return ResponseEntity.status(status).headers(headers).body(body);
    }

    @Override
    protected @Nullable ResponseEntity<Object> handleExceptionInternal(Exception ex, @Nullable Object body,
            HttpHeaders headers, HttpStatusCode statusCode, WebRequest request)
    {
        String message = "The request could not be processed.";
        ProblemDetail problemDetail = null;

        if (body instanceof ProblemDetail detailBody)
        {
            problemDetail = detailBody;
        }
        else if (ex instanceof org.springframework.web.ErrorResponse errorResponse)
        {
            problemDetail = errorResponse.getBody();
        }

        if (problemDetail != null && problemDetail.getDetail() != null)
        {
            message = problemDetail.getDetail();
        }

        ErrorResponse errorResponse = this.buildErrorResponse(statusCode, message, this.getPath(request), List.of());

        return ResponseEntity.status(statusCode).headers(headers).body(errorResponse);
    }

    private ErrorResponse buildErrorResponse(HttpStatusCode status, String message, String path, List<ErrorDetail> details)
    {
        HttpStatus httpStatus = HttpStatus.resolve(status.value());
        String reasonPhrase = httpStatus == null ? "Unknown" : httpStatus.getReasonPhrase();

        return new ErrorResponse(Instant.now(), status.value(), reasonPhrase, message, path, details);
    }

    private String getPath(WebRequest request)
    {
        return ((ServletWebRequest) request).getRequest().getRequestURI();
    }

    private String getParameterName(ParameterValidationResult result)
    {
        RequestParam requestParam = result.getMethodParameter().getParameterAnnotation(RequestParam.class);

        if (requestParam != null && !requestParam.name().isEmpty())
        {
            return requestParam.name();
        }

        return result.getMethodParameter().getParameterName();
    }
}
