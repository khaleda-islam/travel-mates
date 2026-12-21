package com.onetrip.controller;

import com.onetrip.dto.CreateExpenseRequest;
import com.onetrip.dto.ExpenseResponse;
import com.onetrip.service.ExpenseService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.UUID;

/** US-008: shared expense endpoints (equal split only in Iteration 1). */
@RestController
@RequestMapping("/api/v1/trips/{tripId}/expenses")
public class ExpenseController {

    private final ExpenseService expenseService;

    public ExpenseController(ExpenseService expenseService) {
        this.expenseService = expenseService;
    }

    /** 201 for a new expense, 200 with the original body when the same idempotency key is retried. */
    @PostMapping
    public ResponseEntity<ExpenseResponse> create(
            @PathVariable UUID tripId,
            @Valid @RequestBody CreateExpenseRequest request,
            @AuthenticationPrincipal UUID currentUserId) {
        ExpenseService.CreateResult result = expenseService.create(tripId, currentUserId, request);
        HttpStatus status = result.created() ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(result.expense());
    }

    /** Lists expenses for a trip. */
    @GetMapping
    public ResponseEntity<Page<ExpenseResponse>> list(
            @PathVariable UUID tripId,
            Pageable pageable,
            @AuthenticationPrincipal UUID currentUserId) {
        Page<ExpenseResponse> expenses = expenseService.list(tripId, currentUserId, pageable);
        return ResponseEntity.ok(expenses);
    }

    /** Deletes an expense and its splits. Only the person who added it may do this; balances recalculate on the next read. */
    @DeleteMapping("/{expenseId}")
    public ResponseEntity<Void> delete(
            @PathVariable UUID tripId,
            @PathVariable UUID expenseId,
            @AuthenticationPrincipal UUID currentUserId) {
        expenseService.delete(tripId, expenseId, currentUserId);
        return ResponseEntity.noContent().build();
    }
}
