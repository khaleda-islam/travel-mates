package com.onetrip.dto;

import java.util.UUID;

/** US-012: a single suggested transfer from a debtor to a creditor (integer cents) */
public record SettlementTransferResponse (
    UUID fromMemberId,
    String fromDisplayName,
    UUID toMemberId,
    String toDisplayName,
    Long amountCents
) {
    
}
