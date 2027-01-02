package com.streamflix.api.profile;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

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

        return jdbcTemplate.query(sql, this::mapProfile, accountId, size, offset);
    }

    private Profile mapProfile(ResultSet row, int rowNumber) throws SQLException
    {
        return new Profile(
                row.getInt("id"),
                row.getString("name"),
                row.getInt("age_classification_id"),
                row.getString("image_url"));
    }

    public Optional<Profile> findProfile(int accountId, int id)
    {
        String sql = "SELECT id, name, age_classification_id, image_url FROM v_api_profile " +
                "WHERE account_id = ? AND id = ?";
        return jdbcTemplate.query(sql, this::mapProfile, accountId, id).stream().findFirst();
    }

    public int createProfile(int accountId, ProfileInput input)
    {
        Integer id = jdbcTemplate.queryForObject("CALL sp_create_profile(?, ?, ?, ?)", Integer.class,
                accountId, input.name().strip(), input.ageClassificationId(), input.imageUrl());
        if (id == null)
        {
            throw new IllegalStateException("Profile creation returned no ID.");
        }
        return id;
    }

    public void updateProfile(int accountId, int id, ProfileInput input)
    {
        jdbcTemplate.update("CALL sp_update_profile(?, ?, ?, ?, ?)",
                accountId, id, input.name().strip(), input.ageClassificationId(), input.imageUrl());
    }

    public void deleteProfile(int accountId, int id)
    {
        jdbcTemplate.update("CALL sp_delete_profile(?, ?)", accountId, id);
    }

    public Optional<Preferences> findPreferences(int accountId, int id)
    {
        List<Integer> genres = jdbcTemplate.queryForList(
                "SELECT genre_id FROM v_api_preference_genre WHERE account_id = ? AND profile_id = ? ORDER BY genre_id",
                Integer.class, accountId, id);
        List<Integer> guides = jdbcTemplate.queryForList(
                "SELECT viewing_guide_id FROM v_api_preference_guide " +
                "WHERE account_id = ? AND profile_id = ? ORDER BY viewing_guide_id",
                Integer.class, accountId, id);

        String sql = "SELECT content_type, min_id, max_id FROM v_api_preferences WHERE account_id = ? AND profile_id = ?";
        return jdbcTemplate.query(sql, (row, rowNumber) -> new Preferences(
                genres, row.getString("content_type"), row.getInt("min_id"), row.getInt("max_id"), guides),
                accountId, id).stream().findFirst();
    }

    public void replacePreferences(int accountId, int id, Preferences input)
    {
        // Lists contain only integers, so their text form is a JSON array, e.g. [1, 3].
        jdbcTemplate.update("CALL sp_replace_preferences(?, ?, ?, ?, ?, ?, ?)",
                accountId, id, input.contentType(), input.minAgeClassificationId(), input.maxAgeClassificationId(),
                input.genreIds().toString(), input.excludedGuidelineIds().toString());
    }
}
