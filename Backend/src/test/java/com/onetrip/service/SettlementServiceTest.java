package com.onetrip.service;

import com.onetrip.dto.BalanceSummaryResponse;
import com.onetrip.dto.MemberBalanceResponse;
import com.onetrip.dto.SettlementPlanResponse;
import com.onetrip.dto.SettlementTransferResponse;
import com.onetrip.exception.AccessDeniedException;
import com.onetrip.model.BalanceStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SettlementServiceTest {

    private final UUID tripId = UUID.randomUUID();
    private final UUID actorId = UUID.randomUUID();

    @Mock
    private BalanceService balanceService;

    private SettlementService settlementService;

    @BeforeEach
    void setUp() {
        settlementService = new SettlementService(balanceService);
    }

    @Test
    @DisplayName("returns empty transfer plan when all members are settled")
    void calculateSettlements_AllSettled() {
        UUID m1 = UUID.randomUUID();
        UUID m2 = UUID.randomUUID();
        when(balanceService.calculateBalances(tripId, actorId))
                .thenReturn(new BalanceSummaryResponse(tripId, List.of(
                        new MemberBalanceResponse(m1, "Amadi", 0L, BalanceStatus.SETTLED),
                        new MemberBalanceResponse(m2, "Kiran", 0L, BalanceStatus.SETTLED)), 0L));

        SettlementPlanResponse plan = settlementService.calculateSettlements(tripId, actorId);

        assertEquals(tripId, plan.tripId());
        assertTrue(plan.transfers().isEmpty());
        assertEquals(0, plan.transferCount());
        assertEquals(0L, plan.totalSettledCents());
    }

    @Test
    @DisplayName("minimizes transfers using greedy max-creditor / max-debtor matching")
    void calculateSettlements_GreedyMinCashFlow() {
        UUID alice = UUID.randomUUID();
        UUID bob = UUID.randomUUID();
        UUID carol = UUID.randomUUID();
        UUID dave = UUID.randomUUID();

        when(balanceService.calculateBalances(tripId, actorId))
                .thenReturn(new BalanceSummaryResponse(tripId, List.of(
                        new MemberBalanceResponse(alice, "Alice", 5_000L, BalanceStatus.OWED),
                        new MemberBalanceResponse(bob, "Bob", 2_000L, BalanceStatus.OWED),
                        new MemberBalanceResponse(carol, "Carol", -4_000L, BalanceStatus.OWES),
                        new MemberBalanceResponse(dave, "Dave", -3_000L, BalanceStatus.OWES)), 0L));

        SettlementPlanResponse plan = settlementService.calculateSettlements(tripId, actorId);

        assertEquals(3, plan.transferCount());
        assertEquals(7_000L, plan.totalSettledCents());

        SettlementTransferResponse first = plan.transfers().get(0);
        assertEquals(carol, first.fromMemberId());
        assertEquals(alice, first.toMemberId());
        assertEquals(4_000L, first.amountCents());

        SettlementTransferResponse second = plan.transfers().get(1);
        assertEquals(dave, second.fromMemberId());
        assertEquals(bob, second.toMemberId());
        assertEquals(2_000L, second.amountCents());

        SettlementTransferResponse third = plan.transfers().get(2);
        assertEquals(dave, third.fromMemberId());
        assertEquals(alice, third.toMemberId());
        assertEquals(1_000L, third.amountCents());
    }

    @Test
    @DisplayName("propagates AccessDeniedException from BalanceService")
    void calculateSettlements_NonMemberDenied() {
        when(balanceService.calculateBalances(tripId, actorId))
                .thenThrow(new AccessDeniedException("not a member"));

        assertThrows(AccessDeniedException.class,
                () -> settlementService.calculateSettlements(tripId, actorId));
    }
}