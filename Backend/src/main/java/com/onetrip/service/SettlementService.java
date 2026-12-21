package com.onetrip.service;

import com.onetrip.dto.BalanceSummaryResponse;
import com.onetrip.dto.MemberBalanceResponse;
import com.onetrip.dto.SettlementPlanResponse;
import com.onetrip.dto.SettlementTransferResponse;
import com.onetrip.exception.LedgerIntegrityException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;
import java.util.UUID;

/** US-012: O(N log N) greedy settle-up engine built on BalanceService. */

@Service 
public class SettlementService {
    
    private final BalanceService balanceService;

    public SettlementService(BalanceService balanceService) {
        this.balanceService = balanceService;
    }

    @Transactional(readOnly = true)
    public SettlementPlanResponse calculateSettlements(UUID tripId, UUID actorId) {
        BalanceSummaryResponse summary = balanceService.calculateBalances(tripId, actorId);

        Comparator<MemberLedgerNode> byAmountDescThenId = Comparator
                .comparingLong(MemberLedgerNode::remainingCents)
                .reversed()
                .thenComparing(node -> node.memberId().toString());

        PriorityQueue<MemberLedgerNode> creditors = new PriorityQueue<>(byAmountDescThenId);
        PriorityQueue<MemberLedgerNode> debtors = new PriorityQueue<>(byAmountDescThenId);

        for (MemberBalanceResponse balance : summary.balances()) {
            long net = balance.netBalanceCents();
            if (net > 0L) {
                creditors.add(new MemberLedgerNode(balance.memberId(), balance.displayName(), net));
            } else if (net < 0L) {
                debtors.add(new MemberLedgerNode(balance.memberId(), balance.displayName(), Math.negateExact(net)));
            }
        }

        List<SettlementTransferResponse> transfers = new ArrayList<>();
        Long totalSettledCents = 0L;

        while (!creditors.isEmpty() && !debtors.isEmpty()) {
            MemberLedgerNode creditor = creditors.poll();
            MemberLedgerNode debtor = debtors.poll();

            long transferCents = Math.min(creditor.remainingCents(), debtor.remainingCents());

            transfers.add(new SettlementTransferResponse(
                    debtor.memberId(),
                    debtor.displayName(),
                    creditor.memberId(),
                    creditor.displayName(),
                    transferCents
            ));
            totalSettledCents = Math.addExact(totalSettledCents, transferCents);


            Long creditorLeft = creditor.remainingCents() - transferCents;
            if (creditorLeft > 0L) {
                creditors.add(new MemberLedgerNode(creditor.memberId(), creditor.displayName(), creditorLeft));
            }

            Long debtorLeft = debtor.remainingCents() - transferCents;
            if (debtorLeft > 0L) {
                debtors.add(new MemberLedgerNode(debtor.memberId(), debtor.displayName(), debtorLeft));
            }
        }

        if (!creditors.isEmpty() || !debtors.isEmpty()) {
            throw new LedgerIntegrityException("Cannot settle trip balances because net balances do not sum to zero.");
        }

        return new SettlementPlanResponse(
            summary.tripId(),
            List.copyOf(transfers),
            transfers.size(),
            totalSettledCents
        );
    }

    private record MemberLedgerNode(UUID memberId, String displayName, long remainingCents) {}
}
