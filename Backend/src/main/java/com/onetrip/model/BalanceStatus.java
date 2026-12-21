package com.onetrip.model;

/**
 * Represents the status of a user's balance.
 */
// members net ledger state
public enum BalanceStatus {
    OWES,
    OWED,
    SETTLED;

public static BalanceStatus fromNetBalance(long netBalanceCents) {
    if (netBalanceCents > 0) {
        return BalanceStatus.OWED;
    } else if (netBalanceCents < 0) {
        return BalanceStatus.OWES;
    } else {
        return BalanceStatus.SETTLED;
    }
}
}
