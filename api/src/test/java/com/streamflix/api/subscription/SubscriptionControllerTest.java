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
import java.math.BigDecimal;
import java.time.LocalDate;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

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

    @Test
    void changeSubscription_validPlan_returnsUpdatedSubscription() throws Exception
    {
        var authentication = new UsernamePasswordAuthenticationToken(
                "3",
                null,
                List.of(new SimpleGrantedAuthority("ROLE_ACCOUNT_HOLDER"))
        );

        SubscriptionResponse subscription = new SubscriptionResponse(
                8,
                "UHD",
                "ACTIVE",
                null,
                null
        );

        when(this.repository.changeSubscription(3, 1, "UHD"))
                .thenReturn(subscription);

        this.mockMvc.perform(
                        put("/v1/subscriptions/1")
                                .principal(authentication)
                                .contentType(MediaType.APPLICATION_JSON)
                                .accept(MediaType.APPLICATION_JSON)
                                .content("{\"plan\":\"UHD\"}")
                )
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON
                ))
                .andExpect(jsonPath("$.id").value(8))
                .andExpect(jsonPath("$.plan").value("UHD"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.trialEndsAt").doesNotExist())
                .andExpect(jsonPath("$.discount").doesNotExist());

        verify(this.repository).changeSubscription(3, 1, "UHD");
    }

    @Test
    void changeSubscription_contentManager_returns403() throws Exception
    {
        var authentication = new UsernamePasswordAuthenticationToken(
                "6",
                null,
                List.of(new SimpleGrantedAuthority("ROLE_CONTENT_MANAGER"))
        );

        this.mockMvc.perform(
                        put("/v1/subscriptions/1")
                                .principal(authentication)
                                .contentType(MediaType.APPLICATION_JSON)
                                .accept(MediaType.APPLICATION_JSON)
                                .content("{\"plan\":\"UHD\"}")
                )
                .andExpect(status().isForbidden());

        verifyNoInteractions(this.repository);
    }

    @Test
    void changeSubscription_samePlan_returns409() throws Exception
    {
        var authentication = new UsernamePasswordAuthenticationToken(
                "3",
                null,
                List.of(new SimpleGrantedAuthority("ROLE_ACCOUNT_HOLDER"))
        );

        // simulate the error returned by the procedure
        SQLException sqlError = new SQLException(
                "(conn=22) CONFLICT: The selected plan is already active",
                "45000",
                1644
        );

        doThrow(new UncategorizedSQLException(
                "change subscription",
                "CALL sp_change_subscription(?, ?, ?)",
                sqlError
        ))
                .when(this.repository)
                .changeSubscription(3, 1, "HD");

        this.mockMvc.perform(
                        put("/v1/subscriptions/1")
                                .principal(authentication)
                                .contentType(MediaType.APPLICATION_JSON)
                                .accept(MediaType.APPLICATION_JSON)
                                .content("{\"plan\":\"HD\"}")
                )
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value(
                        "The selected plan is already active"
                ));
    }

    @Test
    void changeSubscription_invalidPlan_returns400() throws Exception
    {
        var authentication = new UsernamePasswordAuthenticationToken(
                "3",
                null,
                List.of(new SimpleGrantedAuthority("ROLE_ACCOUNT_HOLDER"))
        );

        this.mockMvc.perform(
                        put("/v1/subscriptions/1")
                                .principal(authentication)
                                .contentType(MediaType.APPLICATION_JSON)
                                .accept(MediaType.APPLICATION_JSON)
                                .content("{\"plan\":\"4K\"}")
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.details[0].field").value("plan"));

        verifyNoInteractions(this.repository);
    }

    @Test
    void changeSubscription_missingPlan_returns400() throws Exception
    {
        var authentication = new UsernamePasswordAuthenticationToken(
                "3",
                null,
                List.of(new SimpleGrantedAuthority("ROLE_ACCOUNT_HOLDER"))
        );

        this.mockMvc.perform(
                        put("/v1/subscriptions/1")
                                .principal(authentication)
                                .contentType(MediaType.APPLICATION_JSON)
                                .accept(MediaType.APPLICATION_JSON)
                                .content("{}")
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[0].field").value("plan"));

        verifyNoInteractions(this.repository);
    }

    @Test
    void changeSubscription_missingAuthentication_returns401() throws Exception
    {
        this.mockMvc.perform(
                        put("/v1/subscriptions/1")
                                .contentType(MediaType.APPLICATION_JSON)
                                .accept(MediaType.APPLICATION_JSON)
                                .content("{\"plan\":\"UHD\"}")
                )
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(this.repository);
    }

    @Test
    void changeSubscription_notFoundSignal_returns404() throws Exception
    {
        var authentication = new UsernamePasswordAuthenticationToken(
                "1",
                null,
                List.of(new SimpleGrantedAuthority("ROLE_ACCOUNT_HOLDER"))
        );

        SQLException sqlError = new SQLException(
                "(conn=22) NOT_FOUND",
                "45000",
                1644
        );

        doThrow(new UncategorizedSQLException(
                "change subscription",
                "CALL sp_change_subscription(?, ?, ?)",
                sqlError
        ))
                .when(this.repository)
                .changeSubscription(1, 1, "UHD");

        this.mockMvc.perform(
                        put("/v1/subscriptions/1")
                                .principal(authentication)
                                .contentType(MediaType.APPLICATION_JSON)
                                .accept(MediaType.APPLICATION_JSON)
                                .content("{\"plan\":\"UHD\"}")
                )
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value(
                        "The requested resource was not found."
                ));

        verify(this.repository).changeSubscription(1, 1, "UHD");
    }

    @Test
    void changeSubscription_xmlRequest_returnsXmlWithDiscount() throws Exception
    {
        var authentication = new UsernamePasswordAuthenticationToken(
                "7",
                null,
                List.of(new SimpleGrantedAuthority("ROLE_ACCOUNT_HOLDER"))
        );

        SubscriptionDiscount discount = new SubscriptionDiscount(
                new BigDecimal("2.00"),
                LocalDate.of(2027, 2, 1)
        );

        SubscriptionResponse subscription = new SubscriptionResponse(
                10,
                "UHD",
                "ACTIVE",
                null,
                discount
        );

        when(this.repository.changeSubscription(7, 3, "UHD"))
                .thenReturn(subscription);

        this.mockMvc.perform(
                        put("/v1/subscriptions/3")
                                .principal(authentication)
                                .contentType(MediaType.APPLICATION_XML)
                                .accept(MediaType.APPLICATION_XML)
                                .content("<planRequest><plan>UHD</plan></planRequest>")
                )
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_XML
                ))
                .andExpect(xpath("/subscription/id").string("10"))
                .andExpect(xpath("/subscription/plan").string("UHD"))
                .andExpect(xpath("/subscription/status").string("ACTIVE"))
                .andExpect(xpath("/subscription/discount/amount").number(2.0))
                .andExpect(xpath("/subscription/discount/validUntil").string(
                        "2027-02-01"
                ))
                .andExpect(xpath("/subscription/trialEndsAt").doesNotExist());

        verify(this.repository).changeSubscription(7, 3, "UHD");
    }
}
