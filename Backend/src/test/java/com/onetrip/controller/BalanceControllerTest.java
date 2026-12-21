package com.onetrip.controller;

import com.onetrip.dto.BalanceSummaryResponse;
import com.onetrip.dto.MemberBalanceResponse;
import com.onetrip.model.BalanceStatus;
import com.onetrip.security.SecurityContextHelper;
import com.onetrip.service.BalanceService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BalanceControllerTest {

    @Mock
    private BalanceService balanceService;

    @Mock
    private SecurityContextHelper securityContextHelper;

    @InjectMocks
    private BalanceController balanceController;

    @Test
    @DisplayName("GET /api/v1/trips/{tripId}/balances returns 200 OK with zero-sum summary")
    void getTripBalances_returnsOkWithBalanceSummary() {
        UUID tripId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID member1Id = UUID.randomUUID();
        UUID member2Id = UUID.randomUUID();

        BalanceSummaryResponse mockResponse = new BalanceSummaryResponse(
                tripId,
                List.of(
                        new MemberBalanceResponse(member1Id, "Alex", 6000L, BalanceStatus.OWED),
                        new MemberBalanceResponse(member2Id, "Blair", -6000L, BalanceStatus.OWES)
                ),
                0L
        );

        when(securityContextHelper.requireCurrentUserId()).thenReturn(userId);
        when(balanceService.calculateBalances(tripId, userId)).thenReturn(mockResponse);

        ResponseEntity<BalanceSummaryResponse> response = balanceController.getTripBalances(tripId);
        BalanceSummaryResponse body = Objects.requireNonNull(response.getBody());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(body.tripId()).isEqualTo(tripId);
        assertThat(body.totalNetBalanceCents()).isZero();
        assertThat(body.balances()).hasSize(2);
    }
}