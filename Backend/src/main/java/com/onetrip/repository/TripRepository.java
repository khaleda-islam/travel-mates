package com.onetrip.repository;

import com.onetrip.model.TripEntity;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository 
public interface TripRepository extends JpaRepository<TripEntity, UUID> {

  @Query("""
            SELECT t FROM TripEntity t
            JOIN MembershipEntity m ON m.tripId = t.id
            WHERE m.userId = :userId AND m.status = 'ACTIVE'
            ORDER BY t.createdAt DESC
            """)
    Page<TripEntity> findActiveTripsByUserId(@Param("userId") UUID userId, Pageable pageable);

    /**
     * Locks the trip row until the surrounding transaction ends. Expense creation uses it so two
     * writes on the same trip run one after the other and every committed state stays zero-sum.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM TripEntity t WHERE t.id = :tripId")
    Optional<TripEntity> findByIdForUpdate(@Param("tripId") UUID tripId);

    

}