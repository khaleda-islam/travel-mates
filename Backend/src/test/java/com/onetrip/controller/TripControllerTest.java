package com.onetrip.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.onetrip.dto.CreateTripRequest;
import com.onetrip.dto.TripResponse;
import com.onetrip.exception.AccessDeniedException;
import com.onetrip.service.TripService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TripController.class)
@AutoConfigureMockMvc(addFilters = false) // Focus on controller contract testing
@SuppressWarnings("null")
class TripControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private TripService tripService;

    @Test
    @DisplayName("POST /api/v1/trips should create trip and return 201 Created")
    @WithMockUser
    void createTrip_ValidPayload_Returns201() throws Exception {
        UUID tripId = UUID.randomUUID();
        CreateTripRequest request = new CreateTripRequest(
            "Graduation Trip",
            1L,
            2L,
            LocalDate.of(2026, 7, 1),
            LocalDate.of(2026, 7, 7)
        );

        TripResponse response = new TripResponse(
            tripId,
            "Graduation Trip",
            "Banff, Canada",
            1L,
            "Canada",
            2L,
            "Banff",
            LocalDate.of(2026, 7, 1),
            LocalDate.of(2026, 7, 7),
            Instant.now(),
            "ORGANIZER"
        );

        when(tripService.createTrip(any(CreateTripRequest.class), any())).thenReturn(response);

        mockMvc.perform(post("/api/v1/trips")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsBytes(request)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").value(tripId.toString()))
            .andExpect(jsonPath("$.name").value("Graduation Trip"))
            .andExpect(jsonPath("$.destination").value("Banff, Canada"))
            .andExpect(jsonPath("$.countryId").value(1))
            .andExpect(jsonPath("$.cityName").value("Banff"))
            .andExpect(jsonPath("$.role").value("ORGANIZER"));
    }

    @Test
    @DisplayName("POST /api/v1/trips should fail with 400 when name is blank")
    @WithMockUser
    void createTrip_BlankName_Returns400() throws Exception {
        CreateTripRequest request = new CreateTripRequest(
            "",
            1L,
            2L,
            LocalDate.of(2026, 7, 1),
            LocalDate.of(2026, 7, 7)
        );

        mockMvc.perform(post("/api/v1/trips")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("GET /api/v1/trips should return active trips with 200 OK")
    @WithMockUser
    void getTrips_ReturnsPageOfTrips() throws Exception {
        UUID tripId = UUID.randomUUID();
        TripResponse summary = new TripResponse(
            tripId,
            "Algonquin Camping",
            "Algonquin Park",
            LocalDate.of(2026, 8, 10),
            LocalDate.of(2026, 8, 14),
            Instant.now()
        );

        when(tripService.getTripsForUser(any(), any(Pageable.class)))
            .thenReturn(new PageImpl<>(List.of(summary)));

        mockMvc.perform(get("/api/v1/trips")
                .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[0].name").value("Algonquin Camping"));
    }

    @Test
    @DisplayName("PUT /api/v1/trips/{id} should save the new details and return 200 OK")
    @WithMockUser
    void updateTrip_ValidPayload_Returns200() throws Exception {
        UUID tripId = UUID.randomUUID();
        CreateTripRequest request = new CreateTripRequest(
            "Graduation Trip 2", 1L, 2L, LocalDate.of(2026, 7, 2), LocalDate.of(2026, 7, 8));
        TripResponse response = new TripResponse(
            tripId, "Graduation Trip 2", "Banff, Canada", 1L, "Canada", 2L, "Banff",
            LocalDate.of(2026, 7, 2), LocalDate.of(2026, 7, 8), Instant.now(), "ORGANIZER");

        when(tripService.updateTrip(eq(tripId), any(), any(CreateTripRequest.class))).thenReturn(response);

        mockMvc.perform(put("/api/v1/trips/{id}", tripId)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsBytes(request)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("Graduation Trip 2"))
            .andExpect(jsonPath("$.destination").value("Banff, Canada"));
    }

    @Test
    @DisplayName("PUT /api/v1/trips/{id} should return 403 when the caller is not the organizer")
    @WithMockUser
    void updateTrip_NotOrganizer_Returns403() throws Exception {
        UUID tripId = UUID.randomUUID();
        CreateTripRequest request = new CreateTripRequest(
            "Graduation Trip 2", null, null, null, null);

        when(tripService.updateTrip(eq(tripId), any(), any(CreateTripRequest.class)))
            .thenThrow(new AccessDeniedException("Organizer privilege is required to perform this action"));

        mockMvc.perform(put("/api/v1/trips/{id}", tripId)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsBytes(request)))
            .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("PUT /api/v1/trips/{id} should fail with 400 when the name is blank")
    @WithMockUser
    void updateTrip_BlankName_Returns400() throws Exception {
        CreateTripRequest request = new CreateTripRequest("", null, null, null, null);

        mockMvc.perform(put("/api/v1/trips/{id}", UUID.randomUUID())
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsBytes(request)))
            .andExpect(status().isBadRequest());
    }
}
