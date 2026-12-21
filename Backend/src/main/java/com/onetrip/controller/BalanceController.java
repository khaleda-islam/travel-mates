package com.onetrip.controller;

import com.onetrip.dto.BalanceSummaryResponse;
import com.onetrip.security.SecurityContextHelper;
import com.onetrip.service.BalanceService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/trips/{tripId}/balances")
public class BalanceController {

    private final BalanceService balanceService;
    private final SecurityContextHelper securityContextHelper;

    public BalanceController(BalanceService balanceService, SecurityContextHelper securityContextHelper) {
        this.balanceService = balanceService;
        this.securityContextHelper = securityContextHelper;
    }

    @GetMapping
    public ResponseEntity<BalanceSummaryResponse> getTripBalances(@PathVariable UUID tripId) {
        UUID currentUserId = securityContextHelper.requireCurrentUserId();
        BalanceSummaryResponse summary = balanceService.calculateBalances(tripId, currentUserId);
        return ResponseEntity.ok(summary);
    }
}