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
import java.time.Instant;
import java.util.Optional;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;


public class SubscriptionControllerTest
{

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

    @Test
    void listSubscriptions_accountHolder_returnsPage() throws Exception
    {
        var authentication = new UsernamePasswordAuthenticationToken(
                "3",
                null,
                List.of(new SimpleGrantedAuthority("ROLE_ACCOUNT_HOLDER"))
        );

        SubscriptionResponse active = new SubscriptionResponse(
                2,
                "HD",
                "ACTIVE",
                null,
                null
        );

        SubscriptionResponse trial = new SubscriptionResponse(
                1,
                null,
                "TRIAL",
                Instant.parse("2026-12-22T10:00:00Z"),
                null
        );

        when(this.repository.findByAccountId(3, 0, 20))
                .thenReturn(List.of(active, trial));
        when(this.repository.countByAccountId(3))
                .thenReturn(2);

        this.mockMvc.perform(
                        get("/v1/subscriptions")
                                .principal(authentication)
                                .accept(MediaType.APPLICATION_JSON)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.content[0].id").value(2))
                .andExpect(jsonPath("$.content[0].status").value("ACTIVE"))
                .andExpect(jsonPath("$.content[1].id").value(1))
                .andExpect(jsonPath("$.content[1].status").value("TRIAL"));

        verify(this.repository).findByAccountId(3, 0, 20);
        verify(this.repository).countByAccountId(3);
    }

    @Test
    void listSubscriptions_missingAuthentication_returns401() throws Exception
    {
        this.mockMvc.perform(
                        get("/v1/subscriptions")
                                .accept(MediaType.APPLICATION_JSON)
                )
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(this.repository);
    }

    @Test
    void listSubscriptions_contentManager_returns403() throws Exception
    {
        var authentication = new UsernamePasswordAuthenticationToken(
                "6",
                null,
                List.of(new SimpleGrantedAuthority("ROLE_CONTENT_MANAGER"))
        );

        this.mockMvc.perform(
                        get("/v1/subscriptions")
                                .principal(authentication)
                                .accept(MediaType.APPLICATION_JSON)
                )
                .andExpect(status().isForbidden());

        verifyNoInteractions(this.repository);
    }

    @Test
    void getSubscription_accountHolder_returnsSubscription() throws Exception
    {
        var authentication = new UsernamePasswordAuthenticationToken(
                "3",
                null,
                List.of(new SimpleGrantedAuthority("ROLE_ACCOUNT_HOLDER"))
        );

        SubscriptionResponse subscription = new SubscriptionResponse(
                1,
                "HD",
                "ACTIVE",
                null,
                null
        );

        when(this.repository.findById(3, 1))
                .thenReturn(Optional.of(subscription));

        this.mockMvc.perform(
                        get("/v1/subscriptions/1")
                                .principal(authentication)
                                .accept(MediaType.APPLICATION_JSON)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.plan").value("HD"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        verify(this.repository).findById(3, 1);
    }

    @Test
    void getSubscription_notFound_returns404() throws Exception
    {
        var authentication = new UsernamePasswordAuthenticationToken(
                "3",
                null,
                List.of(new SimpleGrantedAuthority("ROLE_ACCOUNT_HOLDER"))
        );

        when(this.repository.findById(3, 999))
                .thenReturn(Optional.empty());

        this.mockMvc.perform(
                        get("/v1/subscriptions/999")
                                .principal(authentication)
                                .accept(MediaType.APPLICATION_JSON)
                )
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        verify(this.repository).findById(3, 999);
    }

    @Test
    void getSubscription_invalidId_returns400() throws Exception
    {
        var authentication = new UsernamePasswordAuthenticationToken(
                "3",
                null,
                List.of(new SimpleGrantedAuthority("ROLE_ACCOUNT_HOLDER"))
        );

        this.mockMvc.perform(
                        get("/v1/subscriptions/0")
                                .principal(authentication)
                                .accept(MediaType.APPLICATION_JSON)
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        verifyNoInteractions(this.repository);
    }

    @Test
    void getSubscription_xmlRequest_returnsXml() throws Exception
    {
        var authentication = new UsernamePasswordAuthenticationToken(
                "3",
                null,
                List.of(new SimpleGrantedAuthority("ROLE_ACCOUNT_HOLDER"))
        );

        SubscriptionResponse subscription = new SubscriptionResponse(
                1,
                "HD",
                "ACTIVE",
                null,
                null
        );

        when(this.repository.findById(3, 1))
                .thenReturn(Optional.of(subscription));

        this.mockMvc.perform(
                        get("/v1/subscriptions/1")
                                .principal(authentication)
                                .accept(MediaType.APPLICATION_XML)
                )
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_XML))
                .andExpect(xpath("/subscription/id").string("1"))
                .andExpect(xpath("/subscription/plan").string("HD"))
                .andExpect(xpath("/subscription/status").string("ACTIVE"));

        verify(this.repository).findById(3, 1);
    }

    @Test
    void listPlans_public_returnsJsonPage() throws Exception
    {
        PlanResponse sd = new PlanResponse("SD", List.of("SD"), new BigDecimal("7.99"), "EUR");
        PlanResponse hd = new PlanResponse("HD", List.of("SD", "HD"), new BigDecimal("10.99"), "EUR");
        PlanResponse uhd = new PlanResponse("UHD", List.of("SD", "HD", "UHD"), new BigDecimal("13.99"), "EUR");

        when(this.repository.findPlans(0, 20))
                .thenReturn(List.of(sd, hd, uhd));
        when(this.repository.countPlans())
                .thenReturn(3);

        this.mockMvc.perform(
                        get("/v1/subscriptions/plans")
                                .accept(MediaType.APPLICATION_JSON)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.content[0].plan").value("SD"))
                .andExpect(jsonPath("$.content[0].monthlyPrice").value(7.99))
                .andExpect(jsonPath("$.content[0].currency").value("EUR"))
                .andExpect(jsonPath("$.content[1].plan").value("HD"))
                .andExpect(jsonPath("$.content[1].qualities[1]").value("HD"))
                .andExpect(jsonPath("$.content[2].plan").value("UHD"));

        verify(this.repository).findPlans(0, 20);
        verify(this.repository).countPlans();
    }

    @Test
    void listPlans_xmlRequest_returnsXmlPage() throws Exception
    {
        PlanResponse sd = new PlanResponse("SD", List.of("SD"), new BigDecimal("7.99"), "EUR");

        when(this.repository.findPlans(0, 20))
                .thenReturn(List.of(sd));
        when(this.repository.countPlans())
                .thenReturn(1);

        this.mockMvc.perform(
                        get("/v1/subscriptions/plans")
                                .accept(MediaType.APPLICATION_XML)
                )
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_XML))
                .andExpect(xpath("/page/totalElements").string("1"))
                .andExpect(xpath("/page/content/item[1]/plan").string("SD"))
                .andExpect(xpath("/page/content/item[1]/qualities/item[1]").string("SD"))
                .andExpect(xpath("/page/content/item[1]/monthlyPrice").number(7.99))
                .andExpect(xpath("/page/content/item[1]/currency").string("EUR"));

        verify(this.repository).findPlans(0, 20);
        verify(this.repository).countPlans();
    }

    @Test
    void createSubscription_validPlan_returns201AndLocation() throws Exception
    {
        var authentication = new UsernamePasswordAuthenticationToken(
                "1",
                null,
                List.of(new SimpleGrantedAuthority("ROLE_ACCOUNT_HOLDER"))
        );

        SubscriptionResponse subscription = new SubscriptionResponse(
                11,
                "HD",
                "ACTIVE",
                null,
                null
        );

        when(this.repository.takeOutSubscription(1, "HD"))
                .thenReturn(subscription);

        this.mockMvc.perform(
                        post("/v1/subscriptions")
                                .principal(authentication)
                                .contentType(MediaType.APPLICATION_JSON)
                                .accept(MediaType.APPLICATION_JSON)
                                .content("{\"plan\":\"HD\"}")
                )
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/v1/subscriptions/11"))
                .andExpect(jsonPath("$.id").value(11))
                .andExpect(jsonPath("$.plan").value("HD"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        verify(this.repository).takeOutSubscription(1, "HD");
    }

    @Test
    void createSubscription_alreadyActive_returns409() throws Exception
    {
        var authentication = new UsernamePasswordAuthenticationToken(
                "3",
                null,
                List.of(new SimpleGrantedAuthority("ROLE_ACCOUNT_HOLDER"))
        );

        SQLException sqlError = new SQLException(
                "(conn=22) CONFLICT: A paid subscription is already active",
                "45000",
                1644
        );

        doThrow(new UncategorizedSQLException(
                "take out subscription",
                "CALL sp_take_out_subscription(?, ?)",
                sqlError
        ))
                .when(this.repository)
                .takeOutSubscription(3, "HD");

        this.mockMvc.perform(
                        post("/v1/subscriptions")
                                .principal(authentication)
                                .contentType(MediaType.APPLICATION_JSON)
                                .accept(MediaType.APPLICATION_JSON)
                                .content("{\"plan\":\"HD\"}")
                )
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("A paid subscription is already active"));
    }

    @Test
    void createSubscription_invalidPlan_returns400() throws Exception
    {
        var authentication = new UsernamePasswordAuthenticationToken(
                "1",
                null,
                List.of(new SimpleGrantedAuthority("ROLE_ACCOUNT_HOLDER"))
        );

        this.mockMvc.perform(
                        post("/v1/subscriptions")
                                .principal(authentication)
                                .contentType(MediaType.APPLICATION_JSON)
                                .accept(MediaType.APPLICATION_JSON)
                                .content("{\"plan\":\"4K\"}")
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[0].field").value("plan"));

        verifyNoInteractions(this.repository);
    }

    @Test
    void createSubscription_missingAuthentication_returns401() throws Exception
    {
        this.mockMvc.perform(
                        post("/v1/subscriptions")
                                .contentType(MediaType.APPLICATION_JSON)
                                .accept(MediaType.APPLICATION_JSON)
                                .content("{\"plan\":\"HD\"}")
                )
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(this.repository);
    }

    @Test
    void createSubscription_xmlWithDiscount_returns201Xml() throws Exception
    {
        var authentication = new UsernamePasswordAuthenticationToken(
                "7",
                null,
                List.of(new SimpleGrantedAuthority("ROLE_ACCOUNT_HOLDER"))
        );

        SubscriptionDiscount discount = new SubscriptionDiscount(
                new BigDecimal("2.00"),
                LocalDate.of(2027, 3, 29)
        );

        SubscriptionResponse subscription = new SubscriptionResponse(
                12,
                "UHD",
                "ACTIVE",
                null,
                discount
        );

        when(this.repository.takeOutSubscription(7, "UHD"))
                .thenReturn(subscription);

        this.mockMvc.perform(
                        post("/v1/subscriptions")
                                .principal(authentication)
                                .contentType(MediaType.APPLICATION_XML)
                                .accept(MediaType.APPLICATION_XML)
                                .content("<planRequest><plan>UHD</plan></planRequest>")
                )
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/v1/subscriptions/12"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_XML))
                .andExpect(xpath("/subscription/id").string("12"))
                .andExpect(xpath("/subscription/plan").string("UHD"))
                .andExpect(xpath("/subscription/status").string("ACTIVE"))
                .andExpect(xpath("/subscription/discount/amount").number(2.0))
                .andExpect(xpath("/subscription/discount/validUntil").string("2027-03-29"));

        verify(this.repository).takeOutSubscription(7, "UHD");
    }

}
