package com.onetrip.dto;

import java.time.Instant;
import java.util.UUID;

public record LoginResponse(String accessToken, String tokenType, long expiresInSeconds,
                            Instant expiresAt, UserDetails user, String pendingInviteToken) {
    public record UserDetails(UUID id, String email, String displayName, boolean verified) {}

    @Override
    public String toString() { return "LoginResponse[token redacted]"; }
}
