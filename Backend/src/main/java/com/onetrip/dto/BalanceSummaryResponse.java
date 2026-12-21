package com.onetrip.dto;

import java.util.List;
import java.util.UUID;

/**
 * Represents a summary of balances for all members in a trip, including the total net balance.
 */
public record BalanceSummaryResponse(
        UUID tripId,
        List<MemberBalanceResponse> balances,
        long totalNetBalanceCents
) {

}