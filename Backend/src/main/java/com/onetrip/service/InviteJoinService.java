package com.onetrip.service;

import com.onetrip.dto.InvitePreviewResponse;
import com.onetrip.dto.JoinResponse;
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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.Optional;
import java.util.UUID;

/** US-005 / FR-005: preview an invite link and join the trip through it. */
@Service
public class InviteJoinService {

    // Tokens from VerificationTokenUtil are 32 bytes as unpadded Base64URL.
    private static final String TOKEN_FORMAT = "[A-Za-z0-9_-]{43}";

    public record JoinResult(JoinResponse membership, boolean created) {
    }

    private final InviteTokenRepository inviteTokenRepository;
    private final MembershipRepository membershipRepository;
    private final TripRepository tripRepository;
    private final Clock clock;

    @Autowired
    public InviteJoinService(InviteTokenRepository inviteTokenRepository,
                             MembershipRepository membershipRepository,
                             TripRepository tripRepository) {
        this(inviteTokenRepository, membershipRepository, tripRepository, Clock.systemUTC());
    }

    InviteJoinService(InviteTokenRepository inviteTokenRepository,
                      MembershipRepository membershipRepository,
                      TripRepository tripRepository,
                      Clock clock) {
        this.inviteTokenRepository = inviteTokenRepository;
        this.membershipRepository = membershipRepository;
        this.tripRepository = tripRepository;
        this.clock = clock;
    }

    public InvitePreviewResponse preview(String rawToken) {
        TripEntity trip = loadTrip(requireActiveToken(rawToken));
        return new InvitePreviewResponse(trip.getName(), trip.getDestinationLabel(),
                trip.getStartDate(), trip.getEndDate());
    }

    /**
     * Idempotent join (AC-008). Deliberately not one big transaction: a concurrent first join can
     * hit the unique (trip, user) constraint, and the loser then simply reads the winner's row.
     */
    public JoinResult join(String rawToken, UUID userId) {
        InviteToken token = requireActiveToken(rawToken);
        UUID tripId = token.getTripId();

        Optional<MembershipEntity> existing = membershipRepository.findByTripIdAndUserId(tripId, userId);
        if (existing.isPresent()) {
            return existingResult(existing.get());
        }

        try {
            MembershipEntity created = membershipRepository.saveAndFlush(
                    new MembershipEntity(tripId, userId, MembershipRole.MEMBER, MembershipStatus.ACTIVE));
            return new JoinResult(JoinResponse.fromEntity(created), true);
        } catch (DataIntegrityViolationException raced) {
            return existingResult(membershipRepository.findByTripIdAndUserId(tripId, userId).orElseThrow(() -> raced));
        }
    }

    private JoinResult existingResult(MembershipEntity membership) {
        if (membership.getStatus() != MembershipStatus.ACTIVE) {
            throw new AccessDeniedException("You were removed from this trip. Ask the organizer for help.");
        }
        return new JoinResult(JoinResponse.fromEntity(membership), false);
    }

    private InviteToken requireActiveToken(String rawToken) {
        if (rawToken == null || !rawToken.matches(TOKEN_FORMAT)) {
            throw new InviteNotFoundException();
        }
        return inviteTokenRepository.findByTokenHash(VerificationTokenUtil.hashToken(rawToken))
                .filter(token -> token.isActiveAt(clock.instant()))
                .orElseThrow(InviteNotFoundException::new);
    }

    private TripEntity loadTrip(InviteToken token) {
        return tripRepository.findById(token.getTripId()).orElseThrow(InviteNotFoundException::new);
    }
}
