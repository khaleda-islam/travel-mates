package com.onetrip.service;

import com.onetrip.dto.BalanceSummaryResponse;
import com.onetrip.dto.MemberBalanceResponse;
import com.onetrip.exception.AccessDeniedException;
import com.onetrip.exception.LedgerIntegrityException;
import com.onetrip.model.BalanceStatus;
import com.onetrip.model.Expense;
import com.onetrip.model.ExpenseSplit;
import com.onetrip.model.MembershipEntity;
import com.onetrip.model.MembershipRole;
import com.onetrip.model.MembershipStatus;
import com.onetrip.model.User;
import com.onetrip.repository.ExpenseRepository;
import com.onetrip.repository.ExpenseSplitRepository;
import com.onetrip.repository.MembershipRepository;
import com.onetrip.repository.UserRepository;
import com.onetrip.security.AuthorizedMember;
import com.onetrip.security.MembershipAuthorization;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BalanceServiceTest {

    @Mock
    private MembershipAuthorization membershipAuthorization;

    @Mock
    private MembershipRepository membershipRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ExpenseRepository expenseRepository;

    @Mock
    private ExpenseSplitRepository expenseSplitRepository;

    @InjectMocks
    private BalanceService balanceService;

    private UUID tripId;
    private UUID user1Id, user2Id, user3Id;
    private UUID member1Id, member2Id, member3Id;
    private MembershipEntity member1, member2, member3;
    private User user1, user2, user3;

    @BeforeEach
    void setUp() {
        tripId = UUID.randomUUID();

        user1Id = UUID.randomUUID();
        user2Id = UUID.randomUUID();
        user3Id = UUID.randomUUID();

        member1Id = UUID.randomUUID();
        member2Id = UUID.randomUUID();
        member3Id = UUID.randomUUID();

        member1 = new MembershipEntity(tripId, user1Id, MembershipRole.ORGANIZER, MembershipStatus.ACTIVE);
        member1.setId(member1Id);

        member2 = new MembershipEntity(tripId, user2Id, MembershipRole.MEMBER, MembershipStatus.ACTIVE);
        member2.setId(member2Id);

        member3 = new MembershipEntity(tripId, user3Id, MembershipRole.MEMBER, MembershipStatus.ACTIVE);
        member3.setId(member3Id);

        user1 = new User("alex@example.com", "Alex", "hash1");
        user1.setId(user1Id);

        user2 = new User("blair@example.com", "Blair", "hash2");
        user2.setId(user2Id);

        user3 = new User("casey@example.com", "Casey", "hash3");
        user3.setId(user3Id);
    }

    @Test
    @DisplayName("Returns 0 SETTLED balances for all active members when trip has no expenses")
    void calculateBalances_noExpenses_returnsZeroSettled() {
        when(membershipAuthorization.requireActiveMember(user1Id, tripId))
                .thenReturn(new AuthorizedMember(member1Id, tripId, user1Id, MembershipRole.ORGANIZER));
        when(membershipRepository.findAllByTripIdOrderByJoinedAtAsc(tripId))
                .thenReturn(List.of(member1, member2, member3));
        when(expenseRepository.findAllByTripIdOrderByExpenseDateAscCreatedAtAsc(tripId))
                .thenReturn(List.of());
        when(userRepository.findAllById(any()))
                .thenReturn(List.of(user1, user2, user3));

        BalanceSummaryResponse summary = balanceService.calculateBalances(tripId, user1Id);

        assertThat(summary.tripId()).isEqualTo(tripId);
        assertThat(summary.totalNetBalanceCents()).isZero();
        assertThat(summary.balances()).hasSize(3);
        assertThat(summary.balances()).allSatisfy(b -> {
            assertThat(b.netBalanceCents()).isZero();
            assertThat(b.status()).isEqualTo(BalanceStatus.SETTLED);
        });
    }

    @Test
    @DisplayName("Calculates net balances for an even 3-way split (18000 cents -> +12000, -6000, -6000)")
    void calculateBalances_evenSplit_maintainsZeroSum() {
        when(membershipAuthorization.requireActiveMember(user1Id, tripId))
                .thenReturn(new AuthorizedMember(member1Id, tripId, user1Id, MembershipRole.ORGANIZER));
        when(membershipRepository.findAllByTripIdOrderByJoinedAtAsc(tripId))
                .thenReturn(List.of(member1, member2, member3));

        Expense dinner = new Expense(
                tripId, "Shared dinner", 18000L, LocalDate.of(2026, 8, 2),
                member1Id, user1Id, "idem-1");
        dinner.setId(UUID.randomUUID());

        List<ExpenseSplit> splits = dinner.buildEqualSplits(List.of(member1Id, member2Id, member3Id));

        when(expenseRepository.findAllByTripIdOrderByExpenseDateAscCreatedAtAsc(tripId))
                .thenReturn(List.of(dinner));
        when(expenseSplitRepository.findAllByExpenseIdIn(List.of(dinner.getId())))
                .thenReturn(splits);
        when(userRepository.findAllById(any()))
                .thenReturn(List.of(user1, user2, user3));

        BalanceSummaryResponse summary = balanceService.calculateBalances(tripId, user1Id);

        assertThat(summary.totalNetBalanceCents()).isZero();
        assertThat(summary.balances()).containsExactly(
                new MemberBalanceResponse(member1Id, "Alex", 12000L, BalanceStatus.OWED),
                new MemberBalanceResponse(member2Id, "Blair", -6000L, BalanceStatus.OWES),
                new MemberBalanceResponse(member3Id, "Casey", -6000L, BalanceStatus.OWES)
        );
    }

    @Test
    @DisplayName("Handles uneven penny remainder assigned to payer (1000 cents / 3 -> +666, -333, -333)")
    void calculateBalances_pennyRemainder_maintainsZeroSum() {
        when(membershipAuthorization.requireActiveMember(user1Id, tripId))
                .thenReturn(new AuthorizedMember(member1Id, tripId, user1Id, MembershipRole.ORGANIZER));
        when(membershipRepository.findAllByTripIdOrderByJoinedAtAsc(tripId))
                .thenReturn(List.of(member1, member2, member3));

        Expense taxi = new Expense(
                tripId, "Taxi", 1000L, LocalDate.of(2026, 8, 2),
                member1Id, user1Id, "idem-2");
        taxi.setId(UUID.randomUUID());

        // Payer (member1) gets 334 share -> paid 1000 - 334 = +666
        // member2 and member3 get 333 share -> -333 each
        List<ExpenseSplit> splits = taxi.buildEqualSplits(List.of(member1Id, member2Id, member3Id));

        when(expenseRepository.findAllByTripIdOrderByExpenseDateAscCreatedAtAsc(tripId))
                .thenReturn(List.of(taxi));
        when(expenseSplitRepository.findAllByExpenseIdIn(List.of(taxi.getId())))
                .thenReturn(splits);
        when(userRepository.findAllById(any()))
                .thenReturn(List.of(user1, user2, user3));

        BalanceSummaryResponse summary = balanceService.calculateBalances(tripId, user1Id);

        assertThat(summary.totalNetBalanceCents()).isZero();
        assertThat(summary.balances()).containsExactly(
                new MemberBalanceResponse(member1Id, "Alex", 666L, BalanceStatus.OWED),
                new MemberBalanceResponse(member2Id, "Blair", -333L, BalanceStatus.OWES),
                new MemberBalanceResponse(member3Id, "Casey", -333L, BalanceStatus.OWES)
        );
    }

    @Test
    @DisplayName("Throws LedgerIntegrityException when splits do not sum to expense amount")
    void calculateBalances_corruptedSplits_throwsLedgerIntegrityException() {
        when(membershipAuthorization.requireActiveMember(user1Id, tripId))
                .thenReturn(new AuthorizedMember(member1Id, tripId, user1Id, MembershipRole.ORGANIZER));
        when(membershipRepository.findAllByTripIdOrderByJoinedAtAsc(tripId))
                .thenReturn(List.of(member1, member2));

        Expense corrupted = new Expense(
                tripId, "Broken", 5000L, LocalDate.of(2026, 8, 2),
                member1Id, user1Id, "idem-3");
        corrupted.setId(UUID.randomUUID());

        // Splits only sum to 4000 instead of 5000
        List<ExpenseSplit> badSplits = List.of(
                new ExpenseSplit(corrupted.getId(), member1Id, 2000L),
                new ExpenseSplit(corrupted.getId(), member2Id, 2000L)
        );

        when(expenseRepository.findAllByTripIdOrderByExpenseDateAscCreatedAtAsc(tripId))
                .thenReturn(List.of(corrupted));
        when(expenseSplitRepository.findAllByExpenseIdIn(List.of(corrupted.getId())))
                .thenReturn(badSplits);

        assertThatThrownBy(() -> balanceService.calculateBalances(tripId, user1Id))
                .isInstanceOf(LedgerIntegrityException.class)
                .hasMessageContaining("failed split sum validation");
    }

    @Test
    @DisplayName("Rejects non-member access with AccessDeniedException")
    void calculateBalances_nonMember_throwsAccessDenied() {
        UUID outsiderId = UUID.randomUUID();
        when(membershipAuthorization.requireActiveMember(outsiderId, tripId))
                .thenThrow(new AccessDeniedException("User is not an active member of this trip workspace"));

        assertThatThrownBy(() -> balanceService.calculateBalances(tripId, outsiderId))
                .isInstanceOf(AccessDeniedException.class);
    }
}