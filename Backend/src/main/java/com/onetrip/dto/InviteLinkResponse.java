package com.onetrip.dto;

import java.time.Instant;

/** POST /api/v1/trips/{tripId}/invites response (interfaces.md, Invite links). */
public record InviteLinkResponse(String inviteUrl, Instant expiresAt) {
}
