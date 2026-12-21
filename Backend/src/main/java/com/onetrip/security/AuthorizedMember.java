package com.onetrip.security;

import com.onetrip.model.MembershipEntity;
import com.onetrip.model.MembershipRole;

import java.util.UUID;

public record AuthorizedMember(
        UUID membershipId,
        UUID tripId,
        UUID userId,
        MembershipRole role) {
    public static AuthorizedMember fromEntity(MembershipEntity entity) {
        return new AuthorizedMember(
                entity.getId(),
                entity.getTripId(),
                entity.getUserId(),
                entity.getRole());
    }

    public boolean isOrganizer() {
        return this.role() == MembershipRole.ORGANIZER;
    }
}