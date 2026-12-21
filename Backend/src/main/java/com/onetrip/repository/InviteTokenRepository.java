package com.onetrip.repository;

import com.onetrip.model.InviteToken;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface InviteTokenRepository extends JpaRepository<InviteToken, UUID> {

    /** Locked so concurrent regenerate/revoke calls cannot leave two active tokens. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<InviteToken> findByTripIdAndRevokedAtIsNull(UUID tripId);

    Optional<InviteToken> findByTokenHash(String tokenHash);
}
