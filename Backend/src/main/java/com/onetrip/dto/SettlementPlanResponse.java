package com.onetrip.dto;

import java.util.List;
import java.util.UUID;

public record SettlementPlanResponse (
    UUID tripId,
    List<SettlementTransferResponse> transfers,
    int transferCount,
    long totalSettledCents
) {
    
}
