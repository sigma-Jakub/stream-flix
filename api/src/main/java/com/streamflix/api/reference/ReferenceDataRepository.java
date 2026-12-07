package com.streamflix.api.reference;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class ReferenceDataRepository
{
    private final JdbcTemplate jdbcTemplate;

    public ReferenceDataRepository(JdbcTemplate jdbcTemplate)
    {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Integer countGenres()
    {
        return this.jdbcTemplate.queryForObject("SELECT COUNT(*) FROM v_api_genre", Integer.class);
    }

    public List<Genre> findGenres(int page, int size)
    {
        return this.jdbcTemplate.query("SELECT id, name FROM v_api_genre ORDER BY id LIMIT ? OFFSET ?",
                (rs, rowNum) -> new Genre(rs.getInt("id"), rs.getString("name")), size, page * size);
    }

    public Integer countViewingGuidelines()
    {
        return this.jdbcTemplate.queryForObject("SELECT COUNT(*) FROM v_api_viewing_guide", Integer.class);
    }

    public List<ViewingGuideline> findViewingGuidelines(int page, int size)
    {
        return this.jdbcTemplate.query("SELECT id, name FROM v_api_viewing_guide ORDER BY id LIMIT ? OFFSET ?",
                (rs, rowNum) -> new ViewingGuideline(rs.getInt("id"), rs.getString("name")), size, page * size);
    }

    public Integer countAgeClassifications()
    {
        return this.jdbcTemplate.queryForObject("SELECT COUNT(*) FROM v_api_age_classification", Integer.class);
    }

    public List<AgeClassification> findAgeClassifications(int page, int size)
    {
        return this.jdbcTemplate.query("SELECT id, name, minimum_age FROM v_api_age_classification ORDER BY id LIMIT ? OFFSET ?",
                (rs, rowNum) -> new AgeClassification(rs.getInt("id"), rs.getString("name"), rs.getInt("minimum_age")), size, page * size);
    }
}
