package com.onetrip.service;

import com.onetrip.dto.InviteLinkResponse;
import com.onetrip.model.InviteToken;
import com.onetrip.repository.InviteTokenRepository;
import com.onetrip.security.MembershipAuthorization;
import com.onetrip.util.VerificationTokenUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** US-004 / FR-004: organizer-managed reusable invite link. */
@Service
public class InviteService {

    private final InviteTokenRepository inviteTokenRepository;
    private final MembershipAuthorization membershipAuthorization;
    private final Clock clock;
    private final String frontendUrl;

    @Autowired
    public InviteService(InviteTokenRepository inviteTokenRepository,
                         MembershipAuthorization membershipAuthorization,
                         @Value("${app.frontend-url}") String frontendUrl) {
        this(inviteTokenRepository, membershipAuthorization, Clock.systemUTC(), frontendUrl);
    }

    InviteService(InviteTokenRepository inviteTokenRepository,
                  MembershipAuthorization membershipAuthorization,
                  Clock clock,
                  String frontendUrl) {
        this.inviteTokenRepository = inviteTokenRepository;
        this.membershipAuthorization = membershipAuthorization;
        this.clock = clock;
        this.frontendUrl = frontendUrl.endsWith("/")
                ? frontendUrl.substring(0, frontendUrl.length() - 1) : frontendUrl;
    }

    /** Revokes any active token and issues a new one, so exactly one token is active (AC-007). */
    @Transactional
    public InviteLinkResponse generate(UUID tripId, UUID organizerId) {
        membershipAuthorization.requireOrganizer(organizerId, tripId);
        Instant now = clock.instant();

        revokeActive(tripId, now);

        String rawToken = VerificationTokenUtil.generateToken();
        InviteToken token = inviteTokenRepository.save(
                InviteToken.issue(tripId, VerificationTokenUtil.hashToken(rawToken), now));

        return new InviteLinkResponse(frontendUrl + "/join/" + rawToken, token.getExpiresAt());
    }

    /** Immediate and idempotent: revoking when nothing is active is not an error. */
    @Transactional
    public void revokeActive(UUID tripId, UUID organizerId) {
        membershipAuthorization.requireOrganizer(organizerId, tripId);
        revokeActive(tripId, clock.instant());
    }

    private void revokeActive(UUID tripId, Instant now) {
        List<InviteToken> active = inviteTokenRepository.findByTripIdAndRevokedAtIsNull(tripId);
        active.forEach(token -> token.revoke(now));
        inviteTokenRepository.saveAll(active);
    }
}
