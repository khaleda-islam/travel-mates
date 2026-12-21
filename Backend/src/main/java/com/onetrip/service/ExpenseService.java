package com.onetrip.service;

import com.onetrip.dto.CreateExpenseRequest;
import com.onetrip.dto.ExpenseResponse;
import com.onetrip.exception.AccessDeniedException;
import com.onetrip.exception.ExpenseNotFoundException;
import com.onetrip.exception.InvalidExpenseRequestException;
import com.onetrip.exception.PayerNotFoundException;
import com.onetrip.exception.TripNotFoundException;
import com.onetrip.model.Expense;
import com.onetrip.model.ExpenseSplit;
import com.onetrip.model.MembershipEntity;
import com.onetrip.model.MembershipStatus;
import com.onetrip.repository.ExpenseRepository;
import com.onetrip.repository.ExpenseSplitRepository;
import com.onetrip.repository.MembershipRepository;
import com.onetrip.repository.TripRepository;
import com.onetrip.security.MembershipAuthorization;

import jakarta.validation.constraints.Null;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;


/** US-008 / FR-007 and US-009 / FR-008: expense creation with an even (default) or custom split. */
@Service
public class ExpenseService {

    /** {@code created} is false when the request was a retry and the original expense was returned. */
    public record CreateResult(ExpenseResponse expense, boolean created) {
    }

    private final ExpenseRepository expenseRepository;
    private final ExpenseSplitRepository splitRepository;
    private final TripRepository tripRepository;
    private final MembershipRepository membershipRepository;
    private final MembershipAuthorization membershipAuthorization;

    public ExpenseService(ExpenseRepository expenseRepository,
                          ExpenseSplitRepository splitRepository,
                          TripRepository tripRepository,
                          MembershipRepository membershipRepository,
                          MembershipAuthorization membershipAuthorization) {
        this.expenseRepository = expenseRepository;
        this.splitRepository = splitRepository;
        this.tripRepository = tripRepository;
        this.membershipRepository = membershipRepository;
        this.membershipAuthorization = membershipAuthorization;
    }

    /**
     * One short transaction, no network calls:
     * 1. unknown trip is 404, non-member is 403 (before any lock is taken or data is read);
     * 2. lock the trip row so concurrent writes on this trip run one after the other;
     * 3. a retry with the same key returns the original expense;
     * 4. the payer must be an active member; a custom split is validated in full (active members only,
     *    cents above zero, no duplicates, sum equals the amount) before anything is written;
     * 5. the expense and its split rows are saved: one per active member (even) or one per listed member (custom).
     */
    @Transactional
    public CreateResult create(UUID tripId, UUID userId, CreateExpenseRequest request) {
        if (!tripRepository.existsById(tripId)) {
            throw new TripNotFoundException();
        }
        membershipAuthorization.requireActiveMember(userId, tripId);
        tripRepository.findByIdForUpdate(tripId).orElseThrow(TripNotFoundException::new);

        String idempotencyKey = request.idempotencyKey().trim();
        Optional<Expense> existing = expenseRepository
                .findByTripIdAndCreatedByAndIdempotencyKey(tripId, userId, idempotencyKey);
        if (existing.isPresent()) {
            Expense original = existing.get();
            List<ExpenseSplit> splits = splitRepository.findByExpenseId(original.getId());
            return new CreateResult(ExpenseResponse.of(original, splits), false);
        }

        List<UUID> activeMemberIds = membershipRepository
                .findByTripIdAndStatusOrderByJoinedAtAscIdAsc(tripId, MembershipStatus.ACTIVE)
                .stream()
                .map(MembershipEntity::getId)
                .toList();
        UUID payerMemberId = request.payerMemberId();
        if (!activeMemberIds.contains(payerMemberId)) {
            throw new PayerNotFoundException();
        }

        Expense draft = new Expense(
                tripId,
                request.description().trim(),
                request.amountCents(),
                request.expenseDate(),
                payerMemberId,
                userId,
                idempotencyKey);

        // US-009 / FR-008: a custom split is fully validated before anything is written.
        Map<UUID, Long> customShares = null;
        if (request.splitMode() == CreateExpenseRequest.SplitMode.CUSTOM) {
            customShares = toShareMap(request.splits());
            try {
                draft.validateCustomShares(activeMemberIds, customShares);
            } catch (IllegalArgumentException ex) {
                throw new InvalidExpenseRequestException(ex.getMessage());
            }
        }

        Expense expense = expenseRepository.save(draft);

        List<ExpenseSplit> splits = customShares == null
                // BR-004 / BR-006: equal shares, whole remainder to the payer, total equals the amount.
                ? expense.buildEqualSplits(activeMemberIds)
                // FR-008: exact cents per listed member, excluded members get no row.
                : expense.buildCustomSplits(activeMemberIds, customShares);
        expense.validateSplits(splits);
        List<ExpenseSplit> savedSplits = splitRepository.saveAll(splits);

        return new CreateResult(ExpenseResponse.of(expense, savedSplits), true);
    }

    /** Keeps the request order and rejects a member listed twice. */
    private static Map<UUID, Long> toShareMap(List<CreateExpenseRequest.SplitShare> shares) {
        if (shares == null || shares.isEmpty()) {
            throw new InvalidExpenseRequestException("Add at least one member to splits.");
        }
        Map<UUID, Long> byMember = new LinkedHashMap<>();
        for (CreateExpenseRequest.SplitShare share : shares) {
            if (share == null || share.memberId() == null || share.shareCents() == null) {
                throw new InvalidExpenseRequestException(
                        "Every entry in splits needs a memberId and shareCents.");
            }
            if (byMember.put(share.memberId(), share.shareCents()) != null) {
                throw new InvalidExpenseRequestException(
                        "Each member can appear only once in splits.");
            }
        }
        return byMember;
    }

    /**
     * Lists expenses for a trip in chronological order (expenseDate ASC, createdAt ASC).
     * Batch loads splits in a single query to avoid N+1 queries.
     */
    @Null 
    @Transactional(readOnly = true)
    public Page<ExpenseResponse> list(UUID tripId, UUID userId, Pageable pageable) {
        if(!tripRepository.existsById(tripId)) {
            throw new TripNotFoundException();
        }
        membershipAuthorization.requireActiveMember(userId, tripId);

        Page<Expense> expenses = expenseRepository
            .findAllByTripIdOrderByExpenseDateAscCreatedAtAsc(tripId, pageable);
        if (expenses.isEmpty()) {
            return Page.empty(pageable);
        }

        List<UUID> expenseIds = expenses.getContent().stream()
            .map(Expense::getId)
            .toList();
        Map<UUID, List<ExpenseSplit>> splitsByExpenseId = splitRepository
            .findAllByExpenseIdIn(expenseIds)
            .stream()
            .collect(Collectors.groupingBy(ExpenseSplit::getExpenseId));

        return expenses.map(expense -> ExpenseResponse.of(
            expense,
            splitsByExpenseId.getOrDefault(expense.getId(), List.of())
        ));
    }

    /**
     * Deletes an expense together with its splits. Balances and settlements are calculated from the
     * remaining expenses on every read, so they are correct straight away. The trip row is locked, as
     * when an expense is added, so a delete never runs in the middle of another write.
     *
     * @throws TripNotFoundException    if the trip does not exist
     * @throws ExpenseNotFoundException if the expense is not on this trip
     * @throws AccessDeniedException    if the caller is not a member, or did not add the expense
     */
    @Transactional
    public void delete(UUID tripId, UUID expenseId, UUID userId) {
        if (!tripRepository.existsById(tripId)) {
            throw new TripNotFoundException();
        }
        membershipAuthorization.requireActiveMember(userId, tripId);
        tripRepository.findByIdForUpdate(tripId).orElseThrow(TripNotFoundException::new);

        Expense expense = expenseRepository.findById(expenseId)
                .filter(found -> found.getTripId().equals(tripId))
                .orElseThrow(ExpenseNotFoundException::new);
        if (!expense.getCreatedBy().equals(userId)) {
            throw new AccessDeniedException("Only the person who added this expense can delete it");
        }

        splitRepository.deleteAll(splitRepository.findAllByExpenseId(expenseId));
        expenseRepository.delete(expense);
    }
}
