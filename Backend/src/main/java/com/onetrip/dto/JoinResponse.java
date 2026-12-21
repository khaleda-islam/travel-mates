package com.onetrip.dto;

import com.onetrip.model.MembershipEntity;
import com.onetrip.model.MembershipRole;
import com.onetrip.model.MembershipStatus;

import java.util.UUID;

public record JoinResponse(UUID tripId, UUID userId, MembershipRole role, MembershipStatus status) {

    public static JoinResponse fromEntity(MembershipEntity membership) {
        return new JoinResponse(membership.getTripId(), membership.getUserId(),
                membership.getRole(), membership.getStatus());
    }
}
