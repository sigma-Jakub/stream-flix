package com.streamflix.api.profile;

import com.streamflix.api.auth.AuthRepository;
import com.streamflix.api.auth.SecurityConfig;
import com.streamflix.api.auth.TokenAccount;
import com.streamflix.api.auth.TokenGenerator;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Optional;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ProfileController.class)
@Import({SecurityConfig.class, ProfileService.class, TokenGenerator.class})
class ProfileControllerTest
{
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TokenGenerator tokenGenerator;

    @MockitoBean
    private AuthRepository authRepository;

    @MockitoBean
    private ProfileRepository profileRepository;

    @Test
    @WithMockUser(username = "3", roles = "ACCOUNT_HOLDER")
    void createThenReadWithoutLeakingAnotherAccount() throws Exception
    {
        ProfileInput input = new ProfileInput("Ana", 4, null);
        when(profileRepository.createProfile(3, input)).thenReturn(12);
        when(profileRepository.findProfile(3, 12)).thenReturn(Optional.of(new Profile(12, "Ana", 4, null)));

        mockMvc.perform(post("/v1/profiles?accountId=1").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Ana","ageClassificationId":4}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "profiles/12"))
                .andExpect(jsonPath("$.id").value(12));

        mockMvc.perform(get("/v1/profiles/12").accept(MediaType.APPLICATION_XML))
                .andExpect(status().isOk()).andExpect(xpath("/profile/name").string("Ana"));
        mockMvc.perform(get("/v1/profiles/99")).andExpect(status().isNotFound());
        mockMvc.perform(get("/v1/profiles/99/preferences")).andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(username = "3", roles = "ACCOUNT_HOLDER")
    void updateFromXmlAndDeleteUseTheAuthenticatedAccount() throws Exception
    {
        when(profileRepository.findProfile(3, 12)).thenReturn(Optional.of(new Profile(12, "Ana", 4, null)));
        mockMvc.perform(put("/v1/profiles/12").contentType(MediaType.APPLICATION_XML)
                        .content("<profile><name>Ana</name><ageClassificationId>4</ageClassificationId></profile>"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Ana"));
        verify(profileRepository).updateProfile(3, 12, new ProfileInput("Ana", 4, null));
        mockMvc.perform(delete("/v1/profiles/12")).andExpect(status().isNoContent());
        verify(profileRepository).deleteProfile(3, 12);
    }

    @Test
    @WithMockUser(username = "3", roles = "ACCOUNT_HOLDER")
    void preferencesSupportBothFormatsAndSeparateTheTwoLists() throws Exception
    {
        Preferences expected = new Preferences(List.of(1, 3), "FILM", 1, 4, List.of(2));
        when(profileRepository.findPreferences(3, 12)).thenReturn(Optional.of(expected));
        String path = "/v1/profiles/12/preferences";
        mockMvc.perform(put(path).contentType(MediaType.APPLICATION_XML).accept(MediaType.APPLICATION_XML)
                        .content("""
                                <preferences>
                                  <genreIds><item>1</item><item>3</item></genreIds>
                                  <contentType>FILM</contentType>
                                  <minAgeClassificationId>1</minAgeClassificationId>
                                  <maxAgeClassificationId>4</maxAgeClassificationId>
                                  <excludedGuidelineIds><item>2</item></excludedGuidelineIds>
                                </preferences>
                                """))
                .andExpect(status().isOk())
                .andExpect(xpath("/preferences/genreIds/item[2]").string("3"))
                .andExpect(xpath("/preferences/excludedGuidelineIds/item").string("2"));
        verify(profileRepository).replacePreferences(3, 12, expected);
        mockMvc.perform(get(path)).andExpect(status().isOk())
                .andExpect(jsonPath("$.genreIds[1]").value(3))
                .andExpect(jsonPath("$.excludedGuidelineIds[0]").value(2));
    }

    @Test
    @WithMockUser(username = "3", roles = "ACCOUNT_HOLDER")
    void invalidInputNeverReachesTheRepository() throws Exception
    {
        mockMvc.perform(post("/v1/profiles").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":" ","ageClassificationId":0}
                                """)).andExpect(status().isBadRequest());
        mockMvc.perform(put("/v1/profiles/1/preferences").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"genreIds":[1,1],"contentType":"ALL","minAgeClassificationId":1,
                                 "maxAgeClassificationId":3,"excludedGuidelineIds":[]}
                                """)).andExpect(status().isBadRequest());
        mockMvc.perform(post("/v1/profiles").contentType(MediaType.TEXT_PLAIN).content("Ana"))
                .andExpect(status().isUnsupportedMediaType());
        verifyNoInteractions(profileRepository);
    }

    @Test
    void authenticatedAccountDeterminesWhoseProfilesAreReturned() throws Exception
    {
        when(authRepository.findAccountByTokenHash(tokenGenerator.hash("test-token")))
                .thenReturn(Optional.of(new TokenAccount(3, "account_holder")));
        when(profileRepository.countProfiles(3)).thenReturn(1);
        when(profileRepository.findProfiles(3, 0, 20))
                .thenReturn(List.of(new Profile(12, "Family", 2, "/images/family.png")));

        // A caller cannot switch accounts by supplying another ID in the URL.
        mockMvc.perform(get("/v1/profiles?accountId=1").header("Authorization", "Bearer test-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(12))
                .andExpect(jsonPath("$.content[0].name").value("Family"))
                .andExpect(jsonPath("$.content[0].ageClassificationId").value(2))
                .andExpect(jsonPath("$.content[0].imageUrl").value("/images/family.png"))
                .andExpect(jsonPath("$.content[0].accountId").doesNotExist())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.totalPages").value(1));
    }

    @Test
    @WithMockUser(username = "1", roles = "ACCOUNT_HOLDER")
    void secondPageAsXmlOmitsMissingImage() throws Exception
    {
        when(profileRepository.countProfiles(1)).thenReturn(2);
        when(profileRepository.findProfiles(1, 1, 1))
                .thenReturn(List.of(new Profile(2, "Kids", 2, null)));

        mockMvc.perform(get("/v1/profiles?page=1&size=1").accept(MediaType.APPLICATION_XML))
                .andExpect(status().isOk())
                .andExpect(xpath("/page/content/item/name").string("Kids"))
                .andExpect(xpath("/page/content/item/imageUrl").doesNotExist())
                .andExpect(xpath("/page/totalPages").string("2"));
    }

    @Test
    @WithMockUser(username = "1", roles = "ACCOUNT_HOLDER")
    void accountWithoutProfilesGetsAnEmptyPage() throws Exception
    {
        mockMvc.perform(get("/v1/profiles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty())
                .andExpect(jsonPath("$.totalPages").value(0));
    }

    @Test
    void missingOrInvalidTokenReturnsUnauthorized() throws Exception
    {
        mockMvc.perform(get("/v1/profiles")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/v1/profiles").header("Authorization", "Bearer invalid"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(profileRepository);
    }

    @Test
    @WithMockUser(username = "6", roles = "CONTENT_MANAGER")
    void managerCannotListProfiles() throws Exception
    {
        mockMvc.perform(get("/v1/profiles")).andExpect(status().isForbidden());
        mockMvc.perform(get("/v1/profiles/1/preferences")).andExpect(status().isForbidden());
        mockMvc.perform(delete("/v1/profiles/1")).andExpect(status().isForbidden());
        verifyNoInteractions(profileRepository);
    }

    @Test
    @WithMockUser(username = "1", roles = "ACCOUNT_HOLDER")
    void invalidPaginationAndUnsupportedFormatsAreRejected() throws Exception
    {
        for (String query : List.of("page=-1", "size=0", "size=101", "page=abc"))
        {
            mockMvc.perform(get("/v1/profiles?" + query)).andExpect(status().isBadRequest());
        }
        mockMvc.perform(get("/v1/profiles").accept(MediaType.TEXT_PLAIN))
                .andExpect(status().isNotAcceptable());
        verifyNoInteractions(profileRepository);
    }
}
