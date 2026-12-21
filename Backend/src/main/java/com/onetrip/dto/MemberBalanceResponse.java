package com.onetrip.dto;

import com.onetrip.model.BalanceStatus;
import java.util.UUID;


/**
 * Represents the balance information of a member in a trip, including their net balance and balance status.
 */
public record MemberBalanceResponse(
    UUID memberId,
    String displayName,
    long netBalanceCents,
    BalanceStatus status
) {
    public static MemberBalanceResponse of(UUID memberId, String dispayName, long netBalanceCents) {
        return new MemberBalanceResponse(
            memberId,
            dispayName,
            netBalanceCents,
            BalanceStatus.fromNetBalance(netBalanceCents)
        );
    }
}