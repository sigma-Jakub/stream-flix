package com.streamflix.api.reference;

import com.streamflix.api.auth.AuthRepository;
import com.streamflix.api.auth.SecurityConfig;
import com.streamflix.api.auth.TokenAccount;
import com.streamflix.api.auth.TokenGenerator;
import com.streamflix.api.common.Page;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.UncategorizedSQLException;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesPattern;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.xpath;

@WebMvcTest(ReferenceDataController.class)
@Import(SecurityConfig.class)
class ReferenceDataControllerTest
{
    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ReferenceDataService referenceDataService;

    @MockitoBean
    private AuthRepository authRepository;

    @MockitoBean
    private TokenGenerator tokenGenerator;

    @Test
    @WithMockUser
    void listGenres_withoutParameters_returnsFirstPageAsJson() throws Exception
    {
        when(this.referenceDataService.listGenres(0, 20))
                .thenReturn(Page.of(List.of(new Genre(1, "Comedy"), new Genre(2, "Adventure")), 0, 20, 2));

        this.mockMvc.perform(get("/v1/genres"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Comedy"))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(1));
    }

    @Test
    @WithMockUser
    void listGenres_withXmlAcceptHeader_returnsPageAsXml() throws Exception
    {
        when(this.referenceDataService.listGenres(0, 20))
                .thenReturn(Page.of(List.of(new Genre(1, "Comedy")), 0, 20, 1));

        this.mockMvc.perform(get("/v1/genres").accept(MediaType.APPLICATION_XML))
                .andExpect(status().isOk())
                .andExpect(xpath("/page/content/item[1]/name").string("Comedy"))
                .andExpect(xpath("/page/totalPages").string("1"));
    }

    @Test
    @WithMockUser
    void listGenres_withPageAndSize_passesThemToService() throws Exception
    {
        when(this.referenceDataService.listGenres(1, 2))
                .thenReturn(Page.of(List.of(new Genre(3, "Animation"), new Genre(4, "Drama")), 1, 2, 5));

        this.mockMvc.perform(get("/v1/genres").param("page", "1").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].name").value("Animation"))
                .andExpect(jsonPath("$.totalPages").value(3));
    }

    @Test
    @WithMockUser
    void listGenres_withSizeAboveMaximum_returnsBadRequest() throws Exception
    {
        this.mockMvc.perform(get("/v1/genres").param("size", "101"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser
    void listGenres_withNegativePage_returnsBadRequest() throws Exception
    {
        this.mockMvc.perform(get("/v1/genres").param("page", "-1"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void listGenres_withoutLogin_returnsUnauthorized() throws Exception
    {
        this.mockMvc.perform(get("/v1/genres"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").value("Authentication is required."))
                .andExpect(jsonPath("$.path").value("/v1/genres"));
    }

    @Test
    void listGenres_withUnknownToken_returnsUnauthorized() throws Exception
    {
        when(this.tokenGenerator.hash("unknown-token")).thenReturn("unknown-hash");
        when(this.authRepository.findAccountByTokenHash("unknown-hash")).thenReturn(Optional.empty());

        this.mockMvc.perform(get("/v1/genres").header("Authorization", "Bearer unknown-token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Authentication is required."));
    }

    @Test
    void listGenres_withValidToken_returnsOk() throws Exception
    {
        when(this.tokenGenerator.hash("valid-token")).thenReturn("valid-hash");
        when(this.authRepository.findAccountByTokenHash("valid-hash"))
                .thenReturn(Optional.of(new TokenAccount(1, "account_holder")));
        when(this.referenceDataService.listGenres(0, 20)).thenReturn(Page.of(List.of(), 0, 20, 0));

        this.mockMvc.perform(get("/v1/genres").header("Authorization", "Bearer valid-token"))
                .andExpect(status().isOk());
    }

    @Test
    void listGenres_withoutLoginAsXml_returnsXmlErrorBody() throws Exception
    {
        this.mockMvc.perform(get("/v1/genres").accept(MediaType.APPLICATION_XML))
                .andExpect(status().isUnauthorized())
                .andExpect(xpath("/error/status").string("401"))
                .andExpect(xpath("/error/message").string("Authentication is required."));
    }

    @Test
    @WithMockUser
    void listGenres_withSizeAboveMaximum_returnsErrorBodyWithDetails() throws Exception
    {
        this.mockMvc.perform(get("/v1/genres").param("size", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.timestamp").value(matchesPattern("\\d{4}-\\d{2}-\\d{2}T.*Z")))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value("Validation failed."))
                .andExpect(jsonPath("$.path").value("/v1/genres"))
                .andExpect(jsonPath("$.details[0].field").value("size"))
                .andExpect(jsonPath("$.details[0].issue").exists());
    }

    @Test
    @WithMockUser
    void listGenres_withSizeAboveMaximumAsXml_returnsXmlErrorBody() throws Exception
    {
        this.mockMvc.perform(get("/v1/genres").param("size", "101").accept(MediaType.APPLICATION_XML))
                .andExpect(status().isBadRequest())
                .andExpect(xpath("/error/status").string("400"))
                .andExpect(xpath("/error/details/item[1]/field").string("size"));
    }

    @Test
    @WithMockUser
    void listGenres_withTextAsPage_returnsErrorBodyWithDetails() throws Exception
    {
        this.mockMvc.perform(get("/v1/genres").param("page", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.details[0].field").value("page"))
                .andExpect(jsonPath("$.details[0].issue").value("must be of type int"));
    }

    @Test
    @WithMockUser
    void listGenres_whenServiceFails_returnsInternalServerErrorWithoutInternalMessage() throws Exception
    {
        when(this.referenceDataService.listGenres(0, 20)).thenThrow(new IllegalStateException("SELECT secret FROM genre"));

        this.mockMvc.perform(get("/v1/genres"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.error").value("Internal Server Error"))
                .andExpect(jsonPath("$.message").value("An unexpected error occurred."))
                .andExpect(content().string(not(containsString("secret"))));
    }

    @Test
    @WithMockUser
    void listGenres_whenProcedureSignalsNotFound_returnsNotFound() throws Exception
    {
        when(this.referenceDataService.listGenres(0, 20)).thenThrow(signal("(conn=5) NOT_FOUND"));

        this.mockMvc.perform(get("/v1/genres"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("The requested resource was not found."));
    }

    @Test
    @WithMockUser
    void listGenres_whenProcedureSignalsConflictWithMessage_returnsConflictWithThatMessage() throws Exception
    {
        when(this.referenceDataService.listGenres(0, 20)).thenThrow(signal("(conn=5) CONFLICT: Subscription is already cancelled."));

        this.mockMvc.perform(get("/v1/genres"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Subscription is already cancelled."));
    }

    @Test
    @WithMockUser
    void listGenres_whenProcedureSignalsUnknownCodeWord_returnsInternalServerError() throws Exception
    {
        when(this.referenceDataService.listGenres(0, 20)).thenThrow(signal("(conn=5) SOMETHING_ELSE"));

        this.mockMvc.perform(get("/v1/genres"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("An unexpected error occurred."))
                .andExpect(content().string(not(containsString("SOMETHING_ELSE"))));
    }

    @Test
    @WithMockUser
    void listGenres_whenOtherDatabaseErrorOccurs_returnsInternalServerErrorWithoutSql() throws Exception
    {
        when(this.referenceDataService.listGenres(0, 20)).thenThrow(new UncategorizedSQLException("query",
                "SELECT secret FROM genre", new SQLException("Table broken", "42S02")));

        this.mockMvc.perform(get("/v1/genres"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().string(not(containsString("secret"))));
    }

    @Test
    @WithMockUser
    void listGenres_whenDuplicateKey_returnsConflict() throws Exception
    {
        when(this.referenceDataService.listGenres(0, 20)).thenThrow(new DuplicateKeyException("Duplicate entry"));

        this.mockMvc.perform(get("/v1/genres"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("The resource already exists."));
    }

    @Test
    @WithMockUser
    void unknownPath_returnsNotFoundErrorBody() throws Exception
    {
        this.mockMvc.perform(get("/v1/does-not-exist"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.path").value("/v1/does-not-exist"));
    }

    @Test
    @WithMockUser
    void postOnGenres_returnsMethodNotAllowedErrorBody() throws Exception
    {
        this.mockMvc.perform(post("/v1/genres"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.status").value(405))
                .andExpect(jsonPath("$.error").value("Method Not Allowed"));
    }

    private static UncategorizedSQLException signal(String driverMessage)
    {
        return new UncategorizedSQLException("call", "CALL sp_example()", new SQLException(driverMessage, "45000"));
    }
}
