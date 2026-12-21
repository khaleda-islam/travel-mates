package com.onetrip.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.PositiveOrZero;

import java.util.UUID;

/**
 * One member's share of an {@link Expense}. All money is stored as integer cents (BIGINT).
 * Invariant (enforced when splits are built and by {@link Expense#validateSplits}):
 * the sum of {@code shareCents} for an expense equals {@code Expense.amountCents}.
 */
@Entity
@Table(name = "expense_splits")
public class ExpenseSplit {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "expense_id", nullable = false)
    private UUID expenseId;

    @Column(name = "member_id", nullable = false)
    private UUID memberId;

    @PositiveOrZero
    @Column(name = "share_cents", nullable = false)
    private long shareCents;

    public ExpenseSplit() {
    }

    public ExpenseSplit(UUID expenseId, UUID memberId, long shareCents) {
        if (expenseId == null) {
            throw new IllegalArgumentException("expenseId is required");
        }
        if (memberId == null) {
            throw new IllegalArgumentException("memberId is required");
        }
        if (shareCents < 0) {
            throw new IllegalArgumentException("shareCents must not be negative");
        }
        this.expenseId = expenseId;
        this.memberId = memberId;
        this.shareCents = shareCents;
    }

    // Getters (no setters except id: a split is fixed once created)

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public UUID getExpenseId() {
        return expenseId;
    }

    public UUID getMemberId() {
        return memberId;
    }

    public long getShareCents() {
        return shareCents;
    }
}
