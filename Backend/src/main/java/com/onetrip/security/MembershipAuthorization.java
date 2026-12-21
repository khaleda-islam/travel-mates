package com.onetrip.security;

import com.onetrip.exception.AccessDeniedException;

import java.util.UUID;

public interface MembershipAuthorization {
    /**
     * Validates that the specified user is an ACTIVE member of the trip workspace.
     *
     * @param userId UUID of the authenticated user
     * @param tripId UUID of the target trip workspace
     * @return the verified MembershipEntity
     * @throws AccessDeniedException if user is not a member or membership
     *                               is not ACTIVE
     */
    AuthorizedMember requireActiveMember(UUID userId, UUID tripId);

    /**
     * Validates that the specified user is an ACTIVE ORGANIZER of the trip
     * workspace.
     *
     * @param userId UUID of the authenticated user
     * @param tripId UUID of the target trip workspace
     * @return the verified MembershipEntity with ORGANIZER role
     * @throws AccessDeniedException if user is not an active organizer
     */
    AuthorizedMember requireOrganizer(UUID userId, UUID tripId);
}