package com.onetrip.service;

import com.onetrip.dto.BalanceSummaryResponse;
import com.onetrip.dto.MemberBalanceResponse;
import com.onetrip.exception.LedgerIntegrityException;
import com.onetrip.model.Expense;
import com.onetrip.model.ExpenseSplit;
import com.onetrip.model.MembershipEntity;
import com.onetrip.model.MembershipStatus;
import com.onetrip.model.User;
import com.onetrip.repository.ExpenseRepository;
import com.onetrip.repository.ExpenseSplitRepository;
import com.onetrip.repository.MembershipRepository;
import com.onetrip.repository.UserRepository;
import com.onetrip.security.MembershipAuthorization;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class BalanceService {

    private final MembershipAuthorization membershipAuthorization;
    private final MembershipRepository membershipRepository;
    private final UserRepository userRepository;
    private final ExpenseRepository expenseRepository;
    private final ExpenseSplitRepository expenseSplitRepository;

    public BalanceService(
            MembershipAuthorization membershipAuthorization,
            MembershipRepository membershipRepository,
            UserRepository userRepository,
            ExpenseRepository expenseRepository,
            ExpenseSplitRepository expenseSplitRepository) {
        this.membershipAuthorization = membershipAuthorization;
        this.membershipRepository = membershipRepository;
        this.userRepository = userRepository;
        this.expenseRepository = expenseRepository;
        this.expenseSplitRepository = expenseSplitRepository;
    }

    /**
     * Calculates running net balances for a trip workspace and enforces the
     * zero-sum ledger invariant.
     */
    public BalanceSummaryResponse calculateBalances(UUID tripId, UUID actorId) {
        membershipAuthorization.requireActiveMember(actorId, tripId);

        List<MembershipEntity> allTripMemberships = membershipRepository.findAllByTripIdOrderByJoinedAtAsc(tripId);
        Map<UUID, MembershipEntity> membershipById = new LinkedHashMap<>();
        Map<UUID, UUID> userIdToMembershipId = new HashMap<>();

        for (MembershipEntity m : allTripMemberships) {
            membershipById.put(m.getId(), m);
            userIdToMembershipId.put(m.getUserId(), m.getId());
        }

        // Seed running ledger with all ACTIVE members in join order
        Map<UUID, Long> netBalancesByMemberId = new LinkedHashMap<>();
        for (MembershipEntity m : allTripMemberships) {
            if (m.getStatus() == MembershipStatus.ACTIVE) {
                netBalancesByMemberId.put(m.getId(), 0L);
            }
        }

        List<Expense> expenses = expenseRepository.findAllByTripIdOrderByExpenseDateAscCreatedAtAsc(tripId);
        if (!expenses.isEmpty()) {
            List<UUID> expenseIds = new ArrayList<>(expenses.size());
            for (Expense expense : expenses) {
                expenseIds.add(expense.getId());
            }

            List<ExpenseSplit> allSplits = expenseSplitRepository.findAllByExpenseIdIn(expenseIds);
            Map<UUID, List<ExpenseSplit>> splitsByExpenseId = new HashMap<>();
            for (ExpenseSplit split : allSplits) {
                splitsByExpenseId
                        .computeIfAbsent(split.getExpenseId(), k -> new ArrayList<>())
                        .add(split);
            }

            for (Expense expense : expenses) {
                List<ExpenseSplit> splits = splitsByExpenseId.get(expense.getId());
                if (splits == null || splits.isEmpty()) {
                    throw new LedgerIntegrityException(
                            "Expense " + expense.getId() + " has no splits recorded");
                }

                try {
                    expense.validateSplits(splits);
                } catch (IllegalArgumentException ex) {
                    throw new LedgerIntegrityException(
                            "Expense " + expense.getId() + " failed split sum validation: " + ex.getMessage());
                }

                UUID canonicalPayerId = resolveMemberId(expense.getPayerMemberId(), membershipById,
                        userIdToMembershipId);
                long currentPayerBalance = netBalancesByMemberId.getOrDefault(canonicalPayerId, 0L);
                netBalancesByMemberId.put(canonicalPayerId,
                        Math.addExact(currentPayerBalance, expense.getAmountCents()));

                for (ExpenseSplit split : splits) {
                    UUID canonicalParticipantId = resolveMemberId(split.getMemberId(), membershipById,
                            userIdToMembershipId);
                    long currentParticipantBalance = netBalancesByMemberId.getOrDefault(canonicalParticipantId, 0L);
                    netBalancesByMemberId.put(
                            canonicalParticipantId,
                            Math.subtractExact(currentParticipantBalance, split.getShareCents()));
                }
            }
        }

        // Resolve display names for all memberships in the balance map
        Set<UUID> userIds = new LinkedHashSet<>();
        for (UUID memberId : netBalancesByMemberId.keySet()) {
            MembershipEntity membership = membershipById.get(memberId);
            if (membership != null && membership.getUserId() != null) {
                userIds.add(membership.getUserId());
            }
        }

        Map<UUID, String> displayNamesByUserId = new HashMap<>();
        for (User user : userRepository.findAllById(Objects.requireNonNull(userIds))) {
            displayNamesByUserId.put(user.getId(), user.getDisplayName());
        }

        List<MemberBalanceResponse> memberBalances = new ArrayList<>(netBalancesByMemberId.size());
        long totalNetBalanceCents = 0L;

        for (Map.Entry<UUID, Long> entry : netBalancesByMemberId.entrySet()) {
            UUID memberId = entry.getKey();
            long netCents = entry.getValue();
            totalNetBalanceCents = Math.addExact(totalNetBalanceCents, netCents);

            MembershipEntity membership = membershipById.get(memberId);
            String displayName = "Unknown Member";
            if (membership != null && displayNamesByUserId.containsKey(membership.getUserId())) {
                displayName = displayNamesByUserId.get(membership.getUserId());
            }

            memberBalances.add(MemberBalanceResponse.of(memberId, displayName, netCents));
        }

        if (totalNetBalanceCents != 0L) {
            throw new LedgerIntegrityException(
                    "Zero-sum ledger invariant violated for trip " + tripId
                            + ": totalNetBalanceCents=" + totalNetBalanceCents);
        }

        return new BalanceSummaryResponse(tripId, memberBalances, totalNetBalanceCents);
    }

    private UUID resolveMemberId(
            UUID candidateId,
            Map<UUID, MembershipEntity> membershipById,
            Map<UUID, UUID> userIdToMembershipId) {
        if (membershipById.containsKey(candidateId)) {
            return candidateId;
        }
        if (userIdToMembershipId.containsKey(candidateId)) {
            return userIdToMembershipId.get(candidateId);
        }
        return candidateId;
    }
}