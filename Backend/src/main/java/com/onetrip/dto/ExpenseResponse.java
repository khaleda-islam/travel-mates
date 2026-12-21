package com.onetrip.dto;

import com.onetrip.model.Expense;
import com.onetrip.model.ExpenseSplit;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * US-008 / FR-007: the created (or replayed) expense with its split rows. Money is integer cents.
 * {@code createdBy} is the user who added it; only that user may delete it.
 */
public record ExpenseResponse(
        UUID id,
        UUID tripId,
        String description,
        long amountCents,
        LocalDate expenseDate,
        UUID payerMemberId,
        List<Split> splits,
        Instant createdAt,
        UUID createdBy) {

    public record Split(UUID memberId, long shareCents) {
    }

    /** An expense whose creator is not known. */
    public ExpenseResponse(UUID id, UUID tripId, String description, long amountCents,
                           LocalDate expenseDate, UUID payerMemberId, List<Split> splits,
                           Instant createdAt) {
        this(id, tripId, description, amountCents, expenseDate, payerMemberId, splits, createdAt, null);
    }

    /** Splits are sorted by member id so a retry returns exactly the same body as the first call. */
    public static ExpenseResponse of(Expense expense, List<ExpenseSplit> splits) {
        List<Split> sorted = splits.stream()
                .sorted(Comparator.comparing(split -> split.getMemberId().toString()))
                .map(split -> new Split(split.getMemberId(), split.getShareCents()))
                .toList();
        return new ExpenseResponse(
                expense.getId(),
                expense.getTripId(),
                expense.getDescription(),
                expense.getAmountCents(),
                expense.getExpenseDate(),
                expense.getPayerMemberId(),
                sorted,
                expense.getCreatedAt(),
                expense.getCreatedBy());
    }
}
