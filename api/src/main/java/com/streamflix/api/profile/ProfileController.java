package com.streamflix.api.profile;

import com.streamflix.api.common.Page;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@RestController
@RequestMapping(path = "/v1/profiles", produces = {MediaType.APPLICATION_JSON_VALUE, MediaType.APPLICATION_XML_VALUE})
public class ProfileController
{
    private final ProfileService profileService;

    public ProfileController(ProfileService profileService)
    {
        this.profileService = profileService;
    }

    // The token supplies the account ID. The browser only chooses the profile ID.
    private int accountId(Authentication authentication)
    {
        return Integer.parseInt(authentication.getName());
    }

    @PostMapping(consumes = {MediaType.APPLICATION_JSON_VALUE, MediaType.APPLICATION_XML_VALUE})
    public ResponseEntity<Profile> createProfile(Authentication authentication, @Valid @RequestBody ProfileInput input)
    {
        Profile profile = profileService.createProfile(accountId(authentication), input);
        // Relative to the request URL, so this also works through the /api proxy.
        return ResponseEntity.created(URI.create("profiles/" + profile.id())).body(profile);
    }

    @GetMapping
    public Page<Profile> listProfiles(Authentication authentication,
            @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size)
    {
        return profileService.listProfiles(accountId(authentication), page, size);
    }

    @GetMapping("/{id}")
    public Profile getProfile(Authentication authentication, @PathVariable @Positive int id)
    {
        return profileService.getProfile(accountId(authentication), id);
    }

    @PutMapping(path = "/{id}", consumes = {MediaType.APPLICATION_JSON_VALUE, MediaType.APPLICATION_XML_VALUE})
    public Profile updateProfile(Authentication authentication, @PathVariable @Positive int id,
                                 @Valid @RequestBody ProfileInput input)
    {
        return profileService.updateProfile(accountId(authentication), id, input);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteProfile(Authentication authentication, @PathVariable @Positive int id)
    {
        profileService.deleteProfile(accountId(authentication), id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/preferences")
    public Preferences getPreferences(Authentication authentication, @PathVariable @Positive int id)
    {
        return profileService.getPreferences(accountId(authentication), id);
    }

    @PutMapping(path = "/{id}/preferences", consumes = {MediaType.APPLICATION_JSON_VALUE, MediaType.APPLICATION_XML_VALUE})
    public Preferences replacePreferences(Authentication authentication, @PathVariable @Positive int id,
                                           @Valid @RequestBody Preferences input)
    {
        return profileService.replacePreferences(accountId(authentication), id, input);
    }
}
