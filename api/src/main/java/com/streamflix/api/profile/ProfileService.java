package com.streamflix.api.profile;

import com.streamflix.api.common.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
}
