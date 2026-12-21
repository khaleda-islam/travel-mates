package com.onetrip.controller;

import com.onetrip.dto.SettlementPlanResponse;
import com.onetrip.security.SecurityContextHelper;
import com.onetrip.service.SettlementService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** US-012: informational greedy settlement plan endpoint. */
@RestController
@RequestMapping("/api/v1/trips/{tripId}/settlements")
public class SettlementController {

    private final SettlementService settlementService;
    private final SecurityContextHelper securityContextHelper;

    public SettlementController(
            SettlementService settlementService,
            SecurityContextHelper securityContextHelper) {
        this.settlementService = settlementService;
        this.securityContextHelper = securityContextHelper;
    }

    @GetMapping
    public ResponseEntity<SettlementPlanResponse> getSettlements(@PathVariable UUID tripId) {
        UUID currentUserId = securityContextHelper.requireCurrentUserId();
        return ResponseEntity.ok(settlementService.calculateSettlements(tripId, currentUserId));
    }
}