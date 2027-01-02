package com.streamflix.api.profile;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

// Set STREAMFLIX_TEST_DB_URL to a MariaDB database initialized with the project seed scripts.
// The normal Maven build can still run when Docker is offline.
@EnabledIfEnvironmentVariable(named = "STREAMFLIX_TEST_DB_URL", matches = ".+")
@SpringBootTest(properties = "spring.datasource.url=${STREAMFLIX_TEST_DB_URL}")
class ProfileRepositoryTest
{
    @Autowired
    private ProfileRepository repository;

    @Autowired
    private ProfileService service;

    @Test
    void profileWritesAreScopedAndInvalidReplacementsRollBack()
    {
        Profile created = service.createProfile(3, new ProfileInput("QA profile", 6, "/images/qa.png"));
        int id = created.id();
        try
        {
            assertTrue(repository.findProfile(1, id).isEmpty());
            assertThrows(DataAccessException.class, () -> service.deleteProfile(1, id));
            assertEquals(new Preferences(List.of(), "ALL", 1, 6, List.of()), service.getPreferences(3, id));

            Preferences saved = new Preferences(List.of(1, 2), "SERIES", 3, 5, List.of(1));
            assertEquals(saved, service.replacePreferences(3, id, saved));
            Preferences badGuide = new Preferences(List.of(), "ALL", 1, 2, List.of(999999));
            assertThrows(DataAccessException.class, () -> service.replacePreferences(3, id, badGuide));
            assertEquals(saved, service.getPreferences(3, id));

            Profile updated = service.updateProfile(3, id, new ProfileInput("QA child", 2, null));
            assertEquals(new Profile(id, "QA child", 2, null), updated);
            assertEquals(new Preferences(List.of(1, 2), "SERIES", 2, 2, List.of(1)), service.getPreferences(3, id));
            assertThrows(DataAccessException.class, () -> service.replacePreferences(3, id, saved));
        }
        finally
        {
            service.deleteProfile(3, id);
        }
        assertTrue(repository.findProfile(3, id).isEmpty());
        assertTrue(repository.findPreferences(3, id).isEmpty());
    }

    @Test
    void seededAccountsHaveSeparateCountsAndStablePages()
    {
        assertEquals(2, repository.countProfiles(1));
        assertEquals(1, repository.countProfiles(3));
        assertEquals(List.of(new Profile(1, "Main", 6, null)), repository.findProfiles(1, 0, 1));
        assertEquals(List.of(new Profile(2, "Kids", 2, null)), repository.findProfiles(1, 1, 1));
        assertEquals(List.of(new Profile(3, "Main", 6, null)), repository.findProfiles(3, 0, 20));
        assertTrue(repository.findProfiles(3, 1, 1).isEmpty());
    }
}
