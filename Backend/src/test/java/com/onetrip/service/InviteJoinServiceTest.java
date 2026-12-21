package com.onetrip.service;

import com.onetrip.dto.InvitePreviewResponse;
import com.onetrip.exception.AccessDeniedException;
import com.onetrip.exception.InviteNotFoundException;
import com.onetrip.model.InviteToken;
import com.onetrip.model.MembershipEntity;
import com.onetrip.model.MembershipRole;
import com.onetrip.model.MembershipStatus;
import com.onetrip.model.TripEntity;
import com.onetrip.repository.InviteTokenRepository;
import com.onetrip.repository.MembershipRepository;
import com.onetrip.repository.TripRepository;
import com.onetrip.util.VerificationTokenUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// US-005 / FR-005 / AC-008 / SC-006, SC-007
@ExtendWith(MockitoExtension.class)
@SuppressWarnings("null")
class InviteJoinServiceTest {

    private static final Instant NOW = Instant.parse("2026-10-20T12:00:00Z");

    @Mock
    private InviteTokenRepository inviteTokenRepository;
    @Mock
    private MembershipRepository membershipRepository;
    @Mock
    private TripRepository tripRepository;

    private InviteJoinService service;
    private final UUID tripId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();
    private final String rawToken = VerificationTokenUtil.generateToken();

    @BeforeEach
    void setUp() {
        service = new InviteJoinService(inviteTokenRepository, membershipRepository, tripRepository,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private void givenToken(InviteToken token) {
        when(inviteTokenRepository.findByTokenHash(VerificationTokenUtil.hashToken(rawToken)))
                .thenReturn(Optional.of(token));
    }

    private InviteToken activeToken() {
        return InviteToken.issue(tripId, VerificationTokenUtil.hashToken(rawToken), NOW.minusSeconds(60));
    }

    @Test
    @DisplayName("preview returns only the safe trip overview")
    void preview_ReturnsOverview() {
        givenToken(activeToken());
        when(tripRepository.findById(tripId)).thenReturn(Optional.of(
                new TripEntity("Cabin weekend", "Muskoka", LocalDate.of(2026, 8, 2), LocalDate.of(2026, 8, 4))));

        InvitePreviewResponse preview = service.preview(rawToken);

        assertThat(preview.tripName()).isEqualTo("Cabin weekend");
        assertThat(preview.destination()).isEqualTo("Muskoka");
        assertThat(preview.startDate()).isEqualTo(LocalDate.of(2026, 8, 2));
    }

    @Test
    @DisplayName("a first join creates one active MEMBER membership (AC-008)")
    void join_NewMember_CreatesMembership() {
        givenToken(activeToken());
        when(membershipRepository.findByTripIdAndUserId(tripId, userId)).thenReturn(Optional.empty());
        when(membershipRepository.saveAndFlush(any(MembershipEntity.class))).thenAnswer(i -> i.getArgument(0));

        InviteJoinService.JoinResult result = service.join(rawToken, userId);

        assertThat(result.created()).isTrue();
        assertThat(result.membership().role()).isEqualTo(MembershipRole.MEMBER);
        assertThat(result.membership().status()).isEqualTo(MembershipStatus.ACTIVE);
        ArgumentCaptor<MembershipEntity> saved = ArgumentCaptor.forClass(MembershipEntity.class);
        verify(membershipRepository).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getTripId()).isEqualTo(tripId);
        assertThat(saved.getValue().getUserId()).isEqualTo(userId);
    }

    @Test
    @DisplayName("joining again is idempotent and does not create a second membership")
    void join_ExistingMember_IsIdempotent() {
        givenToken(activeToken());
        when(membershipRepository.findByTripIdAndUserId(tripId, userId)).thenReturn(Optional.of(
                new MembershipEntity(tripId, userId, MembershipRole.ORGANIZER, MembershipStatus.ACTIVE)));

        InviteJoinService.JoinResult result = service.join(rawToken, userId);

        assertThat(result.created()).isFalse();
        assertThat(result.membership().role()).isEqualTo(MembershipRole.ORGANIZER);
        verify(membershipRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("a concurrent first join falls back to the existing membership")
    void join_RaceOnUniqueConstraint_ReturnsExisting() {
        givenToken(activeToken());
        MembershipEntity winner = new MembershipEntity(tripId, userId, MembershipRole.MEMBER, MembershipStatus.ACTIVE);
        when(membershipRepository.findByTripIdAndUserId(tripId, userId))
                .thenReturn(Optional.empty(), Optional.of(winner));
        when(membershipRepository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("dup"));

        assertThat(service.join(rawToken, userId).created()).isFalse();
    }

    @Test
    @DisplayName("a removed member cannot re-enter through the link")
    void join_RemovedMember_IsDenied() {
        givenToken(activeToken());
        when(membershipRepository.findByTripIdAndUserId(tripId, userId)).thenReturn(Optional.of(
                new MembershipEntity(tripId, userId, MembershipRole.MEMBER, MembershipStatus.REMOVED)));

        assertThatThrownBy(() -> service.join(rawToken, userId)).isInstanceOf(AccessDeniedException.class);
        verify(membershipRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("a revoked link is rejected (SC-007)")
    void revokedToken_IsNotFound() {
        InviteToken token = activeToken();
        token.revoke(NOW.minusSeconds(1));
        givenToken(token);

        assertThatThrownBy(() -> service.preview(rawToken)).isInstanceOf(InviteNotFoundException.class);
        assertThatThrownBy(() -> service.join(rawToken, userId)).isInstanceOf(InviteNotFoundException.class);
    }

    @Test
    @DisplayName("an expired link is rejected (SC-007)")
    void expiredToken_IsNotFound() {
        givenToken(InviteToken.issue(tripId, VerificationTokenUtil.hashToken(rawToken), NOW.minusSeconds(8 * 86400)));

        assertThatThrownBy(() -> service.join(rawToken, userId)).isInstanceOf(InviteNotFoundException.class);
        verify(membershipRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("an unknown or malformed token is rejected without a database lookup for malformed input")
    void unknownOrMalformedToken_IsNotFound() {
        assertThatThrownBy(() -> service.join("not-a-token", userId)).isInstanceOf(InviteNotFoundException.class);
        assertThatThrownBy(() -> service.preview(null)).isInstanceOf(InviteNotFoundException.class);
        verify(inviteTokenRepository, never()).findByTokenHash(any());

        when(inviteTokenRepository.findByTokenHash(any())).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.preview(rawToken)).isInstanceOf(InviteNotFoundException.class);
    }
}
