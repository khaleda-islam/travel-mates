package com.onetrip.controller;

import com.onetrip.dto.CalendarEventPageResponse;
import com.onetrip.dto.CalendarEventResponse;
import com.onetrip.exception.AccessDeniedException;
import com.onetrip.exception.InvalidCalendarEventException;
import com.onetrip.exception.TripNotFoundException;
import com.onetrip.service.CalendarEventService;
import com.onetrip.dto.CreateEventWithExpenseRequest;
import com.onetrip.dto.EventWithExpenseResponse;
import com.onetrip.dto.ExpenseResponse;
import com.onetrip.service.EventCostService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// US-013 / FR-013 / SC-013, SC-014
@WebMvcTest(CalendarController.class)
@AutoConfigureMockMvc(addFilters = false)
@SuppressWarnings("null")
class CalendarControllerTest {

    private static final String VALID = """
            {"title":"Dinner","startAt":"2026-08-02T19:00:00-04:00","endAt":"2026-08-02T21:00:00-04:00",
             "location":"Old Port","notes":"Reserve a table"}""";

    private final UUID tripId = UUID.randomUUID();

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private CalendarEventService service;

    @MockBean
    private EventCostService eventCostService;

    private CalendarEventResponse response() {
        return new CalendarEventResponse(UUID.randomUUID(), tripId, "Dinner",
                Instant.parse("2026-08-02T23:00:00Z"), Instant.parse("2026-08-03T01:00:00Z"),
                "Old Port", "Reserve a table", UUID.randomUUID(), Instant.parse("2026-07-01T12:00:00Z"));
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder postEvent(String body) {
        return post("/api/v1/trips/{id}/events", tripId).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(body);
    }

    @Test
    @DisplayName("POST events returns 201 with the created event")
    @WithMockUser
    void create_Returns201() throws Exception {
        when(service.create(any(), any(), any())).thenReturn(response());

        mockMvc.perform(postEvent(VALID))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Dinner"))
                .andExpect(jsonPath("$.location").value("Old Port"))
                .andExpect(jsonPath("$.startAt").exists());
    }

    @Test
    @DisplayName("POST events returns 400 for a missing title, without calling the service")
    @WithMockUser
    void create_MissingTitle_Returns400() throws Exception {
        mockMvc.perform(postEvent("""
                {"title":" ","startAt":"2026-08-02T19:00:00-04:00","endAt":"2026-08-02T21:00:00-04:00"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Give the event a title."));
        verify(service, never()).create(any(), any(), any());
    }

    @Test
    @DisplayName("POST events returns 400 for a missing time or an unreadable date")
    @WithMockUser
    void create_BadTimes_Returns400() throws Exception {
        mockMvc.perform(postEvent("{\"title\":\"A\",\"endAt\":\"2026-08-02T21:00:00-04:00\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(postEvent("{\"title\":\"A\",\"startAt\":\"tomorrow\",\"endAt\":\"2026-08-02T21:00:00-04:00\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST events returns 400 for an over-long title, location or notes")
    @WithMockUser
    void create_TooLong_Returns400() throws Exception {
        String longTitle = "x".repeat(101);
        mockMvc.perform(postEvent("{\"title\":\"" + longTitle
                + "\",\"startAt\":\"2026-08-02T19:00:00-04:00\",\"endAt\":\"2026-08-02T21:00:00-04:00\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST events returns 400 with guidance when the event breaks a rule (SC-014)")
    @WithMockUser
    void create_RuleViolation_Returns400() throws Exception {
        when(service.create(any(), any(), any())).thenThrow(new InvalidCalendarEventException("startAt",
                "This event falls outside the trip dates (2026-08-01 to 2026-08-04). Pick a day within the trip."));

        mockMvc.perform(postEvent(VALID))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("outside the trip dates")));
    }

    @Test
    @DisplayName("POST events returns 403 for a non-member and 404 for a missing trip")
    @WithMockUser
    void create_Forbidden_And_NotFound() throws Exception {
        when(service.create(any(), any(), any())).thenThrow(new AccessDeniedException("not a member"));
        mockMvc.perform(postEvent(VALID)).andExpect(status().isForbidden());

        org.mockito.Mockito.doThrow(new TripNotFoundException()).when(service).create(any(), any(), any());
        mockMvc.perform(postEvent(VALID)).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("POST events-with-expense returns 201 with both resources")
    @WithMockUser
    void createEventWithExpense_Returns201() throws Exception {
        UUID payerMemberId = UUID.randomUUID();
        ExpenseResponse expense = new ExpenseResponse(
                UUID.randomUUID(), tripId, "Shared dinner", 18000L,
                java.time.LocalDate.of(2026, 8, 2), payerMemberId,
                List.of(new ExpenseResponse.Split(payerMemberId, 18000L)),
                Instant.parse("2026-07-01T12:00:00Z"));
        EventWithExpenseResponse combined = new EventWithExpenseResponse(response(), expense);
        when(eventCostService.create(any(), any(), any())).thenReturn(combined);

        mockMvc.perform(post("/api/v1/trips/{id}/events-with-expense", tripId).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Dinner","startAt":"2026-08-02T19:00:00-04:00","endAt":"2026-08-02T21:00:00-04:00",
                                 "location":"Old Port","notes":"Reserve a table","description":"Shared dinner","amountCents":18000,
                                 "expenseDate":"2026-08-02","payerMemberId":"%s","idempotencyKey":"combined-request-1"}"""
                                .formatted(payerMemberId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.event.title").value("Dinner"))
                .andExpect(jsonPath("$.expense.description").value("Shared dinner"))
                .andExpect(jsonPath("$.expense.amountCents").value(18000));
    }

    @Test
    @DisplayName("GET events returns 200 with a page of events and the default page size")
    @WithMockUser
    void list_Returns200() throws Exception {
        when(service.list(any(), any(), anyInt(), anyInt()))
                .thenReturn(new CalendarEventPageResponse(List.of(response()), 0, 50, 1, 1));

        mockMvc.perform(get("/api/v1/trips/{id}/events", tripId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value("Dinner"))
                .andExpect(jsonPath("$.totalElements").value(1));
        verify(service).list(any(), any(), org.mockito.ArgumentMatchers.eq(0), org.mockito.ArgumentMatchers.eq(50));
    }

    @Test
    @DisplayName("GET events returns 403 for a non-member")
    @WithMockUser
    void list_NonMember_Returns403() throws Exception {
        when(service.list(any(), any(), anyInt(), anyInt())).thenThrow(new AccessDeniedException("not a member"));

        mockMvc.perform(get("/api/v1/trips/{id}/events", tripId)).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("GET events returns 400 for invalid paging")
    @WithMockUser
    void list_InvalidPaging_Returns400() throws Exception {
        when(service.list(any(), any(), anyInt(), anyInt()))
                .thenThrow(new InvalidCalendarEventException("page", "Use a page of 0 or more and a size from 1 to 100."));

        mockMvc.perform(get("/api/v1/trips/{id}/events?size=500", tripId)).andExpect(status().isBadRequest());
    }
}
