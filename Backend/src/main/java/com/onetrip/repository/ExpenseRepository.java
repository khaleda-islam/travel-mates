package com.onetrip.repository;

import com.onetrip.model.Expense;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository 
public interface ExpenseRepository extends JpaRepository<Expense, UUID> {
    List<Expense> findAllByTripIdOrderByExpenseDateAscCreatedAtAsc(UUID tripId);

    Page<Expense> findAllByTripIdOrderByExpenseDateAscCreatedAtAsc(UUID tripId, Pageable pageable);

    Optional<Expense> findByTripIdAndIdempotencyKey(UUID tripId, String idempotencyKey);

    /** FR-007: a retry with the same key from the same user on the same trip returns the original expense. */
    Optional<Expense> findByTripIdAndCreatedByAndIdempotencyKey(UUID tripId, UUID createdBy, String idempotencyKey);
}