package com.streamflix.api.auth;

import org.springframework.jdbc.core.CallableStatementCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Types;
import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public class AuthRepository
{
    private final JdbcTemplate jdbcTemplate;

    public AuthRepository(JdbcTemplate jdbcTemplate)
    {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Optional<LoginAccount> findLoginAccount(String email)
    {
        return this.jdbcTemplate.query("SELECT id, password_hash, status, application_role, blocked_until FROM v_api_login_account WHERE email = ?",
                (rs, rowNum) -> new LoginAccount(rs.getInt("id"),
                        rs.getString("password_hash"),
                        rs.getString("status"), rs.getString("application_role"),
                        rs.getObject("blocked_until", LocalDateTime.class)), email).stream().findFirst();
    }

    public void recordFailedLogin(int accountId)
    {
        this.jdbcTemplate.update("CALL sp_record_failed_login(?)", accountId);
    }

    public void createAccessToken(int accountId, String tokenHash, LocalDateTime expiresAt)
    {
        this.jdbcTemplate.update("CALL sp_create_access_token(?, ?, ?)", accountId, tokenHash, expiresAt);
    }

    public Optional<TokenAccount> findAccountByTokenHash(String tokenHash)
    {
        return this.jdbcTemplate.query("SELECT account_id, application_role FROM v_api_access_token WHERE token_hash = ?",
                (rs, rowNum) -> new TokenAccount(rs.getInt("account_id"),
                        rs.getString("application_role")), tokenHash).stream().findFirst();
    }

    public void revokeAccessToken(String tokenHash)
    {
        this.jdbcTemplate.update("CALL sp_revoke_access_token(?)", tokenHash);
    }

    public int registerAccount(String email, String passwordHash, String tokenHash, LocalDateTime expiresAt)
    {
        return this.jdbcTemplate.execute("{CALL sp_register_account(?, ?, ?, ?, ?)}",
                (CallableStatementCallback<Integer>) cs ->
                {
                    cs.setString(1, email);
                    cs.setString(2, passwordHash);
                    cs.setString(3, tokenHash);
                    cs.setObject(4, expiresAt);
                    cs.registerOutParameter(5, Types.INTEGER);
                    cs.execute();
                    return cs.getInt(5);
                });
    }
}
