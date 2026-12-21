package com.onetrip.service;

import com.onetrip.dto.InviteLinkResponse;
import com.onetrip.exception.AccessDeniedException;
import com.onetrip.model.InviteToken;
import com.onetrip.repository.InviteTokenRepository;
import com.onetrip.security.MembershipAuthorization;
import com.onetrip.util.VerificationTokenUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// US-004 / FR-004 / AC-006, AC-007 / SC-004, SC-005
@ExtendWith(MockitoExtension.class)
@SuppressWarnings("null")
class InviteServiceTest {

    private static final Instant NOW = Instant.parse("2026-10-20T12:00:00Z");
    private static final String FRONTEND = "http://localhost:3000";

    @Mock
    private InviteTokenRepository repository;

    @Mock
    private MembershipAuthorization authorization;

    private InviteService service;
    private final UUID tripId = UUID.randomUUID();
    private final UUID organizerId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new InviteService(repository, authorization,
                Clock.fixed(NOW, ZoneOffset.UTC), FRONTEND + "/");
    }

    @Test
    @DisplayName("generate returns a join URL and a seven-day expiry, storing only the hash")
    void generate_ReturnsUrlAndStoresHashOnly() {
        when(repository.findByTripIdAndRevokedAtIsNull(tripId)).thenReturn(List.of());
        when(repository.save(any(InviteToken.class))).thenAnswer(i -> i.getArgument(0));

        InviteLinkResponse response = service.generate(tripId, organizerId);

        assertThat(response.expiresAt()).isEqualTo(NOW.plus(Duration.ofDays(7)));
        assertThat(response.inviteUrl()).startsWith(FRONTEND + "/join/");
        String rawToken = response.inviteUrl().substring((FRONTEND + "/join/").length());

        ArgumentCaptor<InviteToken> saved = ArgumentCaptor.forClass(InviteToken.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getTokenHash()).isEqualTo(VerificationTokenUtil.hashToken(rawToken));
        assertThat(saved.getValue().getTokenHash()).isNotEqualTo(rawToken);
        assertThat(saved.getValue().getTripId()).isEqualTo(tripId);
    }

    @Test
    @DisplayName("regenerating revokes the previous token so only the new one is active")
    void generate_RevokesPreviousToken() {
        InviteToken previous = InviteToken.issue(tripId, "b".repeat(64), NOW.minusSeconds(3600));
        when(repository.findByTripIdAndRevokedAtIsNull(tripId)).thenReturn(List.of(previous));
        when(repository.save(any(InviteToken.class))).thenAnswer(i -> i.getArgument(0));

        service.generate(tripId, organizerId);

        assertThat(previous.isActiveAt(NOW)).isFalse();
        assertThat(previous.getRevokedAt()).isEqualTo(NOW);
    }

    @Test
    @DisplayName("each generation produces a different link")
    void generate_ProducesUniqueLinks() {
        when(repository.findByTripIdAndRevokedAtIsNull(tripId)).thenReturn(List.of());
        when(repository.save(any(InviteToken.class))).thenAnswer(i -> i.getArgument(0));

        assertThat(service.generate(tripId, organizerId).inviteUrl())
                .isNotEqualTo(service.generate(tripId, organizerId).inviteUrl());
    }

    @Test
    @DisplayName("revokeActive makes the active token unusable immediately")
    void revokeActive_RevokesToken() {
        InviteToken active = InviteToken.issue(tripId, "c".repeat(64), NOW.minusSeconds(10));
        when(repository.findByTripIdAndRevokedAtIsNull(tripId)).thenReturn(List.of(active));

        service.revokeActive(tripId, organizerId);

        assertThat(active.isActiveAt(NOW)).isFalse();
    }

    @Test
    @DisplayName("revokeActive with no active token succeeds")
    void revokeActive_NothingActive_IsNoOp() {
        when(repository.findByTripIdAndRevokedAtIsNull(tripId)).thenReturn(List.of());

        service.revokeActive(tripId, organizerId);
    }

    @Test
    @DisplayName("a non-organizer cannot generate or revoke (SC-005)")
    void nonOrganizer_IsRejectedBeforeAnyDataAccess() {
        doThrow(new AccessDeniedException("Organizer privilege is required"))
                .when(authorization).requireOrganizer(organizerId, tripId);

        assertThatThrownBy(() -> service.generate(tripId, organizerId))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> service.revokeActive(tripId, organizerId))
                .isInstanceOf(AccessDeniedException.class);

        verify(repository, never()).save(any());
        verify(repository, never()).findByTripIdAndRevokedAtIsNull(any());
    }
}
