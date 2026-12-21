package com.onetrip.controller;

import com.onetrip.dto.InviteLinkResponse;
import com.onetrip.exception.AccessDeniedException;
import com.onetrip.service.InviteService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// US-004 / FR-004 / SC-004, SC-005
@WebMvcTest(InviteController.class)
@AutoConfigureMockMvc(addFilters = false)
@SuppressWarnings("null")
class InviteControllerTest {

    private final UUID tripId = UUID.randomUUID();

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private InviteService inviteService;

    @Test
    @DisplayName("POST invites returns 201 with the invite URL and expiry")
    @WithMockUser
    void generate_Returns201() throws Exception {
        Instant expiry = Instant.parse("2026-10-27T12:00:00Z");
        when(inviteService.generate(any(), any()))
                .thenReturn(new InviteLinkResponse("http://localhost:3000/join/abc", expiry));

        mockMvc.perform(post("/api/v1/trips/{id}/invites", tripId).with(csrf()))
                .andExpect(status().isCreated())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.inviteUrl").value("http://localhost:3000/join/abc"))
                .andExpect(jsonPath("$.expiresAt").exists());
    }

    @Test
    @DisplayName("POST invites returns 403 when the caller is not the organizer")
    @WithMockUser
    void generate_NonOrganizer_Returns403() throws Exception {
        when(inviteService.generate(any(), any()))
                .thenThrow(new AccessDeniedException("Organizer privilege is required"));

        mockMvc.perform(post("/api/v1/trips/{id}/invites", tripId).with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("DELETE invites/active returns 204")
    @WithMockUser
    void revoke_Returns204() throws Exception {
        mockMvc.perform(delete("/api/v1/trips/{id}/invites/active", tripId).with(csrf()))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("DELETE invites/active returns 403 when the caller is not the organizer")
    @WithMockUser
    void revoke_NonOrganizer_Returns403() throws Exception {
        doThrow(new AccessDeniedException("Organizer privilege is required"))
                .when(inviteService).revokeActive(any(), any());

        mockMvc.perform(delete("/api/v1/trips/{id}/invites/active", tripId).with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("a malformed trip id is rejected with 400")
    @WithMockUser
    void generate_BadTripId_Returns400() throws Exception {
        mockMvc.perform(post("/api/v1/trips/not-a-uuid/invites").with(csrf()))
                .andExpect(status().isBadRequest());
    }
}
