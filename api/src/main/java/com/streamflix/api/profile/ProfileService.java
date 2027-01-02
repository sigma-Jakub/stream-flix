package com.streamflix.api.profile;

import com.streamflix.api.common.Page;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;

@Service
public class ProfileService
{
    private final ProfileRepository profileRepository;

    public ProfileService(ProfileRepository profileRepository)
    {
        this.profileRepository = profileRepository;
    }

    // Read the total and the requested page in the same database transaction.
    @Transactional(readOnly = true)
    public Page<Profile> listProfiles(int accountId, int page, int size)
    {
        int total = this.profileRepository.countProfiles(accountId);
        List<Profile> profiles = this.profileRepository.findProfiles(accountId, page, size);
        return Page.of(profiles, page, size, total);
    }

    @Transactional
    public Profile createProfile(int accountId, ProfileInput input)
    {
        int id = profileRepository.createProfile(accountId, input);
        return getProfile(accountId, id);
    }

    public Profile getProfile(int accountId, int id)
    {
        return profileRepository.findProfile(accountId, id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Profile not found."));
    }

    @Transactional
    public Profile updateProfile(int accountId, int id, ProfileInput input)
    {
        profileRepository.updateProfile(accountId, id, input);
        return getProfile(accountId, id);
    }

    // The lock, last-profile check and all child deletes commit or roll back together.
    @Transactional
    public void deleteProfile(int accountId, int id)
    {
        profileRepository.deleteProfile(accountId, id);
    }

    @Transactional(readOnly = true)
    public Preferences getPreferences(int accountId, int id)
    {
        return profileRepository.findPreferences(accountId, id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Profile not found."));
    }

    @Transactional
    public Preferences replacePreferences(int accountId, int id, Preferences input)
    {
        if (hasDuplicates(input.genreIds()) || hasDuplicates(input.excludedGuidelineIds()))
        {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select each genre or guideline only once.");
        }
        profileRepository.replacePreferences(accountId, id, input);
        return getPreferences(accountId, id);
    }

    private boolean hasDuplicates(List<Integer> ids)
    {
        return new HashSet<>(ids).size() != ids.size();
    }
}
