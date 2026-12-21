package com.onetrip.repository;

import com.onetrip.model.MembershipEntity;
import com.onetrip.model.MembershipStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface MembershipRepository extends JpaRepository<MembershipEntity, UUID> {

    Optional<MembershipEntity> findByTripIdAndUserId(UUID tripId, UUID userId);

    Optional<MembershipEntity> findByTripIdAndUserIdAndStatus(UUID tripId, UUID userId, MembershipStatus status);

    boolean existsByTripIdAndUserIdAndStatus(UUID tripId, UUID userId, MembershipStatus status);

    // Added methods to retrieve memberships by trip ID and status, ordered by joined date
    List<MembershipEntity> findAllByTripIdAndStatusOrderByJoinedAtAsc(UUID tripId, MembershipStatus status);

    List<MembershipEntity> findAllByTripIdOrderByJoinedAtAsc(UUID tripId);

    /** Members of a trip with the given status in a stable order (joined first, id as tie-breaker). */
    List<MembershipEntity> findByTripIdAndStatusOrderByJoinedAtAscIdAsc(UUID tripId, MembershipStatus status);
}