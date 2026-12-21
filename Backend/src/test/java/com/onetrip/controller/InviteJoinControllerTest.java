package com.onetrip.controller;

import com.onetrip.dto.InvitePreviewResponse;
import com.onetrip.dto.JoinResponse;
import com.onetrip.exception.InviteNotFoundException;
import com.onetrip.model.MembershipRole;
import com.onetrip.model.MembershipStatus;
import com.onetrip.service.InviteJoinService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// US-005 / FR-005 / SC-006, SC-007
@WebMvcTest(InviteJoinController.class)
@AutoConfigureMockMvc(addFilters = false)
@SuppressWarnings("null")
class InviteJoinControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private InviteJoinService inviteJoinService;

    private JoinResponse membership() {
        return new JoinResponse(UUID.randomUUID(), UUID.randomUUID(), MembershipRole.MEMBER, MembershipStatus.ACTIVE);
    }

    @Test
    @DisplayName("GET preview returns the safe trip overview")
    void preview_Returns200() throws Exception {
        when(inviteJoinService.preview(anyString())).thenReturn(
                new InvitePreviewResponse("Cabin weekend", "Muskoka", LocalDate.of(2026, 8, 2), null));

        mockMvc.perform(get("/api/v1/invites/{t}", "tok"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tripName").value("Cabin weekend"))
                .andExpect(jsonPath("$.destination").value("Muskoka"));
    }

    @Test
    @DisplayName("GET preview returns 404 with a plain message for an invalid link")
    void preview_InvalidToken_Returns404() throws Exception {
        when(inviteJoinService.preview(anyString())).thenThrow(new InviteNotFoundException());

        mockMvc.perform(get("/api/v1/invites/{t}", "bad"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("organizer")));
    }

    @Test
    @DisplayName("POST join returns 201 for a new membership")
    @WithMockUser
    void join_New_Returns201() throws Exception {
        when(inviteJoinService.join(anyString(), any()))
                .thenReturn(new InviteJoinService.JoinResult(membership(), true));

        mockMvc.perform(post("/api/v1/invites/{t}/join", "tok").with(csrf()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("MEMBER"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    @DisplayName("POST join returns 200 when the user is already a member")
    @WithMockUser
    void join_Existing_Returns200() throws Exception {
        when(inviteJoinService.join(anyString(), any()))
                .thenReturn(new InviteJoinService.JoinResult(membership(), false));

        mockMvc.perform(post("/api/v1/invites/{t}/join", "tok").with(csrf()))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("POST join returns 404 for a revoked or expired link")
    @WithMockUser
    void join_InvalidToken_Returns404() throws Exception {
        when(inviteJoinService.join(anyString(), any())).thenThrow(new InviteNotFoundException());

        mockMvc.perform(post("/api/v1/invites/{t}/join", "bad").with(csrf()))
                .andExpect(status().isNotFound());
    }
}
