package com.streamflix.api.subscription;

import java.sql.SQLException;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.http.MediaType;
import org.springframework.jdbc.UncategorizedSQLException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import com.streamflix.api.common.GlobalExceptionHandler;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

public class SubscriptionControllerTest {

    private SubscriptionRepository repository;
    private MockMvc mockMvc;

    @BeforeEach
    void setup()
    {
        this.repository = mock(SubscriptionRepository.class);

        SubscriptionService service = new SubscriptionService(repository);
        SubscriptionController controller = new SubscriptionController(service);

        this.mockMvc = MockMvcBuilders
                .standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void accountHolderCanCancel() throws Exception
    {
        var authentication = new UsernamePasswordAuthenticationToken("3", null, List.of(new SimpleGrantedAuthority("ROLE_ACCOUNT_HOLDER")));

        this.mockMvc.perform(
                        delete("/v1/subscriptions/1")
                                .principal(authentication)
                )
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        // the authenticated account id must reach the repository
        verify(repository).cancelSubscription(3, 1);
    }

    @Test
    void contentManagerCannotCancel() throws Exception
    {
        var authentication = new UsernamePasswordAuthenticationToken("6", null, List.of(new SimpleGrantedAuthority("ROLE_CONTENT_MANAGER")));

        this.mockMvc.perform(
                        delete("/v1/subscriptions/1")
                                .principal(authentication)
                                .accept(MediaType.APPLICATION_JSON)
                )
                .andExpect(status().isForbidden());

        // no database call should happen
        verifyNoInteractions(this.repository);
    }

    @Test
    void missingSubscriptionReturns404() throws Exception
    {
        var authentication = new UsernamePasswordAuthenticationToken("3", null, List.of(new SimpleGrantedAuthority("ROLE_ACCOUNT_HOLDER")));

        // simulate the procedure's error, including the driver prefix
        SQLException sqlError = new SQLException("(conn=22) NOT_FOUND", "45000", 1644);

        doThrow(new UncategorizedSQLException("cancel subscription", "CALL sp_cancel_subscription(?, ?)", sqlError
        ))
                .when(this.repository)
                .cancelSubscription(3, 999999);

        this.mockMvc.perform(
                        delete("/v1/subscriptions/999999")
                                .principal(authentication)
                                .accept(MediaType.APPLICATION_JSON)
                )
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON
                ))
                .andExpect(jsonPath("$.timestamp").isNotEmpty())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message").value(
                        "The requested resource was not found."
                ))
                .andExpect(jsonPath("$.path").value(
                        "/v1/subscriptions/999999"
                ));
    }

    @Test
    void alreadyCancelledReturns409() throws Exception
    {
        var authentication = new UsernamePasswordAuthenticationToken("3", null, List.of(new SimpleGrantedAuthority("ROLE_ACCOUNT_HOLDER")));

        // simulate the procedure saying it is already cancelled
        SQLException sqlError = new SQLException("(conn=22) CONFLICT", "45000", 1644);

        doThrow(new UncategorizedSQLException(
                "cancel subscription",
                "CALL sp_cancel_subscription(?, ?)",
                sqlError
        ))
                .when(this.repository)
                .cancelSubscription(3, 1);

        this.mockMvc.perform(
                        delete("/v1/subscriptions/1")
                                .principal(authentication)
                                .accept(MediaType.APPLICATION_JSON)
                )
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value(
                        "The request conflicts with the current state of the resource."
                ));
    }

    @Test
    void invalidIdReturns400() throws Exception
    {
        var authentication = new UsernamePasswordAuthenticationToken("3", null, List.of(new SimpleGrantedAuthority("ROLE_ACCOUNT_HOLDER")));

       this.mockMvc.perform(
                        delete("/v1/subscriptions/0")
                                .principal(authentication)
                                .accept(MediaType.APPLICATION_JSON)
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        // invalid requests must not reach the database
        verifyNoInteractions(this.repository);
    }

    @Test
    void missingAuthenticationReturns401() throws Exception
    {
        this.mockMvc.perform(
                        delete("/v1/subscriptions/1")
                                .accept(MediaType.APPLICATION_JSON)
                )
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        verifyNoInteractions(this.repository);
    }

    @Test
    void missingSubscriptionReturnsXml() throws Exception
    {
        var authentication = new UsernamePasswordAuthenticationToken("3", null, List.of(new SimpleGrantedAuthority("ROLE_ACCOUNT_HOLDER")));

        SQLException sqlError = new SQLException("(conn=22) NOT_FOUND", "45000", 1644);

        doThrow(new UncategorizedSQLException(
                "cancel subscription",
                "CALL sp_cancel_subscription(?, ?)",
                sqlError
        ))
                .when(this.repository)
                .cancelSubscription(3, 999999);

        this.mockMvc.perform(
                        delete("/v1/subscriptions/999999")
                                .principal(authentication)
                                .accept(MediaType.APPLICATION_XML)
                )
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_XML
                ))
                .andExpect(xpath("/error/timestamp").exists())
                .andExpect(xpath("/error/status").string("404"))
                .andExpect(xpath("/error/error").string("Not Found"))
                .andExpect(xpath("/error/message").string(
                        "The requested resource was not found."
                ))
                .andExpect(xpath("/error/path").string(
                        "/v1/subscriptions/999999"
                ));
    }

    @Test
    void nonNumericIdReturns400() throws Exception
    {
        var authentication = new UsernamePasswordAuthenticationToken("3", null, List.of(new SimpleGrantedAuthority("ROLE_ACCOUNT_HOLDER")));

        this.mockMvc.perform(
                        delete("/v1/subscriptions/abc")
                                .principal(authentication)
                                .accept(MediaType.APPLICATION_JSON)
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validation failed."))
                .andExpect(jsonPath("$.details[0].issue").value(
                        "must be of type int"
                ));

        verifyNoInteractions(this.repository);
    }
}
