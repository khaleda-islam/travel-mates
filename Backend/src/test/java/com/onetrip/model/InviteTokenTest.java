package com.onetrip.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

// US-004 / FR-004 / BR-003
class InviteTokenTest {

    private static final Instant NOW = Instant.parse("2026-10-20T12:00:00Z");

    private InviteToken issue() {
        return InviteToken.issue(UUID.randomUUID(), "a".repeat(64), NOW);
    }

    @Test
    @DisplayName("expires exactly seven days after generation")
    void expiresExactlySevenDaysAfterGeneration() {
        assertThat(issue().getExpiresAt()).isEqualTo(NOW.plus(Duration.ofDays(7)));
    }

    @Test
    @DisplayName("is active until the expiry instant and unusable at and after it")
    void expiryBoundary() {
        InviteToken token = issue();
        Instant expiry = token.getExpiresAt();

        assertThat(token.isActiveAt(NOW)).isTrue();
        assertThat(token.isActiveAt(expiry.minusNanos(1))).isTrue();
        assertThat(token.isActiveAt(expiry)).isFalse();
        assertThat(token.isActiveAt(expiry.plusSeconds(1))).isFalse();
    }

    @Test
    @DisplayName("revocation makes the token unusable immediately")
    void revocationIsImmediate() {
        InviteToken token = issue();

        token.revoke(NOW.plusSeconds(5));

        assertThat(token.isActiveAt(NOW.plusSeconds(5))).isFalse();
        assertThat(token.getRevokedAt()).isEqualTo(NOW.plusSeconds(5));
    }

    @Test
    @DisplayName("revoking twice keeps the first revocation time")
    void revocationIsIdempotent() {
        InviteToken token = issue();

        token.revoke(NOW.plusSeconds(5));
        token.revoke(NOW.plusSeconds(60));

        assertThat(token.getRevokedAt()).isEqualTo(NOW.plusSeconds(5));
    }
}
