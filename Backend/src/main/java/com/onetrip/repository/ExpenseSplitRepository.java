package com.onetrip.repository;

import com.onetrip.model.ExpenseSplit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * Repository for loading all expense splits for a given expense ID or a collection of expense IDs in a single query.
 */

@Repository 
public interface ExpenseSplitRepository extends JpaRepository<ExpenseSplit, UUID> {
    List<ExpenseSplit> findAllByExpenseId(UUID expenseId);

    List<ExpenseSplit> findAllByExpenseIdIn(Collection<UUID> expenseIds);

    List<ExpenseSplit> findByExpenseId(UUID expenseId);
}