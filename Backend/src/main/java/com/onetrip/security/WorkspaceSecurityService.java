package com.onetrip.security;

import com.onetrip.exception.AccessDeniedException;
import com.onetrip.model.MembershipEntity;
import com.onetrip.model.MembershipStatus;
import com.onetrip.repository.MembershipRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class WorkspaceSecurityService implements MembershipAuthorization {
    private final MembershipRepository membershipRepository;

    // Constructor injection of the MembershipRepository
    public WorkspaceSecurityService(MembershipRepository membershipRepository) {
        this.membershipRepository = membershipRepository;
    }

    @Override
    public AuthorizedMember requireActiveMember(UUID userId, UUID tripId) {
        if (userId == null || tripId == null) {
            throw new AccessDeniedException("User ID and Trip ID must not be null");
        }

        MembershipEntity membership = membershipRepository
                .findByTripIdAndUserIdAndStatus(tripId, userId, MembershipStatus.ACTIVE)
                .orElseThrow(() -> new AccessDeniedException("User is not an active member of this trip workspace"));

        return AuthorizedMember.fromEntity(membership);
    }

    @Override
    public AuthorizedMember requireOrganizer(UUID userId, UUID tripId) {
        AuthorizedMember member = requireActiveMember(userId, tripId);

        if (!member.isOrganizer()) {
            throw new AccessDeniedException("Organizer privilege is required to perform this action");
        }

        return member;
    }

}