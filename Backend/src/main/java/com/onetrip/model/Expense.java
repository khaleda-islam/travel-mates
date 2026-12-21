package com.onetrip.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * A shared trip expense. All money is stored as integer cents (BIGINT); no floating point.
 * Equal split is the default (BR-004): the amount is divided across all active members and the
 * whole remainder goes to the payer (BR-006). US-009 / FR-008 adds a custom split where the
 * caller states each participant's exact cents and omitted members owe nothing.
 */
@Entity
@Table(name = "expenses")
public class Expense {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "trip_id", nullable = false)
    private UUID tripId;

    @NotBlank
    @Size(max = 255)
    @Column(nullable = false, length = 255)
    private String description;

    @Positive
    @Column(name = "amount_cents", nullable = false)
    private long amountCents;

    @Column(name = "expense_date", nullable = false)
    private LocalDate expenseDate;

    @Column(name = "payer_member_id", nullable = false)
    private UUID payerMemberId;

    @Column(name = "created_by", nullable = false)
    private UUID createdBy;

    @Column(name = "idempotency_key", nullable = false)
    private String idempotencyKey;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public Expense() {
    }

    public Expense(UUID tripId, String description, long amountCents, LocalDate expenseDate,
                   UUID payerMemberId, UUID createdBy, String idempotencyKey) {
        if (tripId == null) {
            throw new IllegalArgumentException("tripId is required");
        }
        if (description == null || description.isBlank()) {
            throw new IllegalArgumentException("description is required");
        }
        if (amountCents <= 0) {
            throw new IllegalArgumentException("amountCents must be positive");
        }
        if (expenseDate == null) {
            throw new IllegalArgumentException("expenseDate is required");
        }
        if (payerMemberId == null) {
            throw new IllegalArgumentException("payerMemberId is required");
        }
        if (createdBy == null) {
            throw new IllegalArgumentException("createdBy is required");
        }
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new IllegalArgumentException("idempotencyKey is required");
        }
        this.tripId = tripId;
        this.description = description;
        this.amountCents = amountCents;
        this.expenseDate = expenseDate;
        this.payerMemberId = payerMemberId;
        this.createdBy = createdBy;
        this.idempotencyKey = idempotencyKey;
    }

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
    }

    /**
     * Builds one split per active member. Every member gets {@code amountCents / n}; the payer
     * also receives the whole remainder ({@code amountCents % n}), so shares always sum exactly
     * to the expense amount. Split order follows the iteration order of {@code activeMemberIds}.
     * The expense must already have an id (save it first) so the splits can reference it.
     *
     * @throws IllegalStateException    if the expense has no id yet
     * @throws IllegalArgumentException if the member list is empty, has duplicates or nulls, or
     *                                  does not contain the payer
     */
    public List<ExpenseSplit> buildEqualSplits(Collection<UUID> activeMemberIds) {
        if (id == null) {
            throw new IllegalStateException("Expense must be saved (have an id) before splits are built");
        }
        if (activeMemberIds == null || activeMemberIds.isEmpty()) {
            throw new IllegalArgumentException("At least one active member is required");
        }
        Set<UUID> members = new LinkedHashSet<>(activeMemberIds);
        if (members.size() != activeMemberIds.size()) {
            throw new IllegalArgumentException("Active member list must not contain duplicates");
        }
        if (members.contains(null)) {
            throw new IllegalArgumentException("Active member list must not contain null");
        }
        if (!members.contains(payerMemberId)) {
            throw new IllegalArgumentException("Payer must be one of the active members");
        }

        long memberCount = members.size();
        long baseShare = amountCents / memberCount;
        long remainder = amountCents % memberCount;

        List<ExpenseSplit> splits = new ArrayList<>(members.size());
        for (UUID memberId : members) {
            long share = memberId.equals(payerMemberId) ? baseShare + remainder : baseShare;
            splits.add(new ExpenseSplit(id, memberId, share));
        }
        return splits;
    }

    /**
     * US-009 / FR-008: checks a custom split before anything is saved. Works on an unsaved
     * expense. Members left out of the map owe nothing (excluded), and the payer may be left out.
     * Messages are plain language because the service returns them to the client as a 400.
     *
     * @throws IllegalArgumentException if the map is empty, names someone who is not an active
     *                                  member, has a share that is not greater than zero, or does
     *                                  not add up to exactly {@code amountCents}
     */
    public void validateCustomShares(Collection<UUID> activeMemberIds, Map<UUID, Long> shareCentsByMemberId) {
        if (activeMemberIds == null || activeMemberIds.isEmpty()) {
            throw new IllegalArgumentException("At least one active member is required");
        }
        if (shareCentsByMemberId == null || shareCentsByMemberId.isEmpty()) {
            throw new IllegalArgumentException("Add at least one member to splits.");
        }
        long total = 0;
        for (Map.Entry<UUID, Long> entry : shareCentsByMemberId.entrySet()) {
            if (entry.getKey() == null || !activeMemberIds.contains(entry.getKey())) {
                throw new IllegalArgumentException(
                        "Every member in splits must be an active member of this trip.");
            }
            Long share = entry.getValue();
            if (share == null || share <= 0) {
                throw new IllegalArgumentException(
                        "Each custom amount must be greater than zero. Leave a member out of splits instead of entering 0.");
            }
            try {
                total = Math.addExact(total, share);
            } catch (ArithmeticException ex) {
                throw new IllegalArgumentException("Those amounts are too large. Enter smaller amounts.");
            }
        }
        if (total != amountCents) {
            throw new IllegalArgumentException("The custom amounts add up to " + dollars(total)
                    + " but the expense is " + dollars(amountCents)
                    + ". Change the amounts in splits so they add up to the expense total.");
        }
    }

    /**
     * US-009 / FR-008: builds one split row per entry of the map, in the map's iteration order.
     * No remainder logic: the shares must already add up to {@code amountCents} exactly. The
     * expense must already have an id (save it first) so the splits can reference it.
     *
     * @throws IllegalStateException    if the expense has no id yet
     * @throws IllegalArgumentException see {@link #validateCustomShares}
     */
    public List<ExpenseSplit> buildCustomSplits(Collection<UUID> activeMemberIds,
                                                Map<UUID, Long> shareCentsByMemberId) {
        if (id == null) {
            throw new IllegalStateException("Expense must be saved (have an id) before splits are built");
        }
        validateCustomShares(activeMemberIds, shareCentsByMemberId);
        List<ExpenseSplit> splits = new ArrayList<>(shareCentsByMemberId.size());
        for (Map.Entry<UUID, Long> entry : shareCentsByMemberId.entrySet()) {
            splits.add(new ExpenseSplit(id, entry.getKey(), entry.getValue()));
        }
        return splits;
    }

    /** Whole cents to "$12.50" using integer arithmetic only. */
    private static String dollars(long cents) {
        return "$" + (cents / 100) + "." + String.format("%02d", cents % 100);
    }

    /**
     * Checks the aggregate invariant: at least one split and shares summing exactly to
     * {@code amountCents}.
     *
     * @throws IllegalArgumentException if the invariant does not hold
     */
    public void validateSplits(List<ExpenseSplit> splits) {
        if (splits == null || splits.isEmpty()) {
            throw new IllegalArgumentException("An expense must have at least one split");
        }
        long total = 0;
        for (ExpenseSplit split : splits) {
            total = Math.addExact(total, split.getShareCents());
        }
        if (total != amountCents) {
            throw new IllegalArgumentException(
                    "Split total " + total + " does not equal expense amount " + amountCents);
        }
    }

    // Getters (no setters except id: changing the amount after splits exist would break
    // the sum invariant)

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public UUID getTripId() {
        return tripId;
    }

    public String getDescription() {
        return description;
    }

    public long getAmountCents() {
        return amountCents;
    }

    public LocalDate getExpenseDate() {
        return expenseDate;
    }

    public UUID getPayerMemberId() {
        return payerMemberId;
    }

    public UUID getCreatedBy() {
        return createdBy;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
