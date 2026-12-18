package com.streamflix.api.profile;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class ProfileRepository
{
    private final JdbcTemplate jdbcTemplate;

    public ProfileRepository(JdbcTemplate jdbcTemplate)
    {
        this.jdbcTemplate = jdbcTemplate;
    }

    public int countProfiles(int accountId)
    {
        Integer count = this.jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM v_api_profile WHERE account_id = ?",
                Integer.class, accountId
        );

        // condition ? valueIfTrue : valueIfFalse
        return count == null ? 0 : count;
    }

    public List<Profile> findProfiles(int accountId, int page, int size)
    {
        // Page 0 skips nothing. Page 1 skips the first 'size' rows.
        long offset = (long) page * size;
        String sql = "SELECT id, name, age_classification_id, image_url FROM v_api_profile " +
                "WHERE account_id = ? ORDER BY id LIMIT ? OFFSET ?";

        return this.jdbcTemplate.query(sql, (row, rowNumber) -> new Profile(
                row.getInt("id"),
                row.getString("name"),
                row.getInt("age_classification_id"),
                row.getString("image_url")), accountId, size, offset);
    }
}
