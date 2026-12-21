package com.onetrip.controller;

import com.onetrip.dto.SettlementPlanResponse;
import com.onetrip.dto.SettlementTransferResponse;
import com.onetrip.exception.AccessDeniedException;
import com.onetrip.exception.TripNotFoundException;
import com.onetrip.security.SecurityContextHelper;
import com.onetrip.service.SettlementService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(SettlementController.class)
@AutoConfigureMockMvc(addFilters = false)
@SuppressWarnings("null")
class SettlementControllerTest {

    private final UUID tripId = UUID.randomUUID();

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private SettlementService settlementService;

    @MockBean
    private SecurityContextHelper securityContextHelper;

    @Test
    @DisplayName("GET settlements returns 200 with minimized transfer plan")
    @WithMockUser
    void getSettlements_Returns200() throws Exception {
        UUID currentUserId = UUID.randomUUID();
        UUID fromId = UUID.randomUUID();
        UUID toId = UUID.randomUUID();
        SettlementPlanResponse plan = new SettlementPlanResponse(
                tripId,
                List.of(new SettlementTransferResponse(fromId, "Carol", toId, "Alice", 4_000L)),
                1,
                4_000L);

        when(securityContextHelper.requireCurrentUserId()).thenReturn(currentUserId);
        when(settlementService.calculateSettlements(tripId, currentUserId)).thenReturn(plan);

        mockMvc.perform(get("/api/v1/trips/{tripId}/settlements", tripId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tripId").value(tripId.toString()))
                .andExpect(jsonPath("$.transferCount").value(1))
                .andExpect(jsonPath("$.totalSettledCents").value(4000))
                .andExpect(jsonPath("$.transfers[0].fromDisplayName").value("Carol"))
                .andExpect(jsonPath("$.transfers[0].toDisplayName").value("Alice"))
                .andExpect(jsonPath("$.transfers[0].amountCents").value(4000));
    }

    @Test
    @DisplayName("GET settlements returns 404 for missing trip")
    @WithMockUser
    void getSettlements_Returns404() throws Exception {
        UUID currentUserId = UUID.randomUUID();
        when(securityContextHelper.requireCurrentUserId()).thenReturn(currentUserId);
        when(settlementService.calculateSettlements(tripId, currentUserId))
                .thenThrow(new TripNotFoundException());

        mockMvc.perform(get("/api/v1/trips/{tripId}/settlements", tripId))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET settlements returns 403 for non-member")
    @WithMockUser
    void getSettlements_Returns403() throws Exception {
        UUID currentUserId = UUID.randomUUID();
        when(securityContextHelper.requireCurrentUserId()).thenReturn(currentUserId);
        when(settlementService.calculateSettlements(tripId, currentUserId))
                .thenThrow(new AccessDeniedException("not a member"));

        mockMvc.perform(get("/api/v1/trips/{tripId}/settlements", tripId))
                .andExpect(status().isForbidden());
    }
}