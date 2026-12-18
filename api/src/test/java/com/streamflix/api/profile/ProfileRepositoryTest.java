package com.streamflix.api.profile;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Set STREAMFLIX_TEST_DB_URL to a MariaDB database initialized with the project seed scripts.
// The normal Maven build can still run when Docker is offline.
@EnabledIfEnvironmentVariable(named = "STREAMFLIX_TEST_DB_URL", matches = ".+")
@SpringBootTest(properties = "spring.datasource.url=${STREAMFLIX_TEST_DB_URL}")
class ProfileRepositoryTest
{
    @Autowired
    private ProfileRepository repository;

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
