package com.streamflix.api.subscription;

import java.sql.SQLException;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice(assignableTypes = SubscriptionController.class)
public class SubscriptionExceptionHandler {

    // handles errors returned by the database procedure
    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<SubscriptionError> handleDatabaseError(DataAccessException exception, HttpServletRequest request)
    {
        Throwable cause = exception.getMostSpecificCause();

        if (cause instanceof SQLException)
        {
            SQLException sqlException = (SQLException) cause;

            // 45000 is the SQLSTATE used by our SIGNAL statements
            if ("45000".equals(sqlException.getSQLState()))
            {
                String message = sqlException.getMessage();

                if (message != null)
                {
                    message = message.trim();

                    // the database driver may add text before the code word
                    if (message.endsWith("NOT_FOUND"))
                    {
                        return createError(HttpStatus.NOT_FOUND, "Subscription not found", request);
                    }

                    if (message.endsWith("CONFLICT"))
                    {
                        return createError(HttpStatus.CONFLICT, "Subscription is already cancelled", request);
                    }
                }
            }
        }

        // do not send internal database details to the user
        return createError(HttpStatus.INTERNAL_SERVER_ERROR, "Something went wrong", request);
    }

    // handles HTTP errors thrown by our controller
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<SubscriptionError> handleHttpError(ResponseStatusException exception, HttpServletRequest request)
    {
        HttpStatus status = HttpStatus.valueOf(exception.getStatusCode().value());

        return createError(status, status.getReasonPhrase(), request);
    }

    // handles an id that is not a valid integer
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<SubscriptionError> handleInvalidId(MethodArgumentTypeMismatchException exception, HttpServletRequest request)
    {
        return createError(HttpStatus.BAD_REQUEST, "Subscription id must be a valid integer", request);
    }

    // builds the same error response for each case
    private ResponseEntity<SubscriptionError> createError(HttpStatus status, String message, HttpServletRequest request)
    {
        SubscriptionError error = new SubscriptionError(status, message, request.getRequestURI());

        return ResponseEntity.status(status).body(error);
    }
}