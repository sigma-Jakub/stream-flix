package com.streamflix.api.auth;

import java.time.LocalDateTime;

public record LoginAccount(int id, String passwordHash, String status, String applicationRole, LocalDateTime blockedUntil)
{
}
