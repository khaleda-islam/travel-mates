package com.onetrip.controller;

import com.onetrip.dto.ExpenseResponse;
import com.onetrip.exception.AccessDeniedException;
import com.onetrip.exception.ExpenseNotFoundException;
import com.onetrip.exception.InvalidExpenseRequestException;
import com.onetrip.exception.PayerNotFoundException;
import com.onetrip.exception.TripNotFoundException;
import com.onetrip.service.ExpenseService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.data.domain.Pageable;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// US-008 / FR-007 / SC-009; US-009 / FR-008 (custom split, replaces SC-011)
@WebMvcTest(ExpenseController.class)
@AutoConfigureMockMvc(addFilters = false)
@SuppressWarnings("null")
class ExpenseControllerTest {

    private final UUID tripId = UUID.randomUUID();
    private final UUID payerId = UUID.randomUUID();

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ExpenseService service;

    private String body(String amountJson) {
        return """
                {"description":"Shared dinner","amountCents":%s,"expenseDate":"2026-08-02",
                 "payerMemberId":"%s","idempotencyKey":"3f2a6c1e-1111-4222-8333-444455556666"}"""
                .formatted(amountJson, payerId);
    }

    private ExpenseResponse response() {
        return new ExpenseResponse(UUID.randomUUID(), tripId, "Shared dinner", 18_000L,
                LocalDate.parse("2026-08-02"), payerId,
                List.of(new ExpenseResponse.Split(payerId, 18_000L)), Instant.parse("2026-08-02T19:00:00Z"));
    }

    private MockHttpServletRequestBuilder postExpense(String body) {
        return post("/api/v1/trips/{id}/expenses", tripId).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(body);
    }

    @Test
    @DisplayName("POST expenses returns 201 with the expense and its splits")
    @WithMockUser
    void create_Returns201() throws Exception {
        when(service.create(any(), any(), any()))
                .thenReturn(new ExpenseService.CreateResult(response(), true));

        mockMvc.perform(postExpense(body("18000")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.amountCents").value(18000))
                .andExpect(jsonPath("$.splits[0].shareCents").value(18000))
                .andExpect(jsonPath("$.payerMemberId").value(payerId.toString()));
    }

    @Test
    @DisplayName("POST expenses returns 200 with the original expense when the idempotency key is retried")
    @WithMockUser
    void create_Retry_Returns200() throws Exception {
        when(service.create(any(), any(), any()))
                .thenReturn(new ExpenseService.CreateResult(response(), false));

        mockMvc.perform(postExpense(body("18000")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.amountCents").value(18000));
    }

    @Test
    @DisplayName("POST expenses returns 400 for a blank description, without calling the service")
    @WithMockUser
    void create_BlankDescription_Returns400() throws Exception {
        mockMvc.perform(postExpense("""
                {"description":" ","amountCents":500,"expenseDate":"2026-08-02",
                 "payerMemberId":"%s","idempotencyKey":"k1"}""".formatted(payerId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Describe what the expense was for."));
        verify(service, never()).create(any(), any(), any());
    }

    @Test
    @DisplayName("POST expenses returns 400 for a zero, negative or missing amount")
    @WithMockUser
    void create_BadAmount_Returns400() throws Exception {
        mockMvc.perform(postExpense(body("0")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("The amount must be greater than zero."));
        mockMvc.perform(postExpense(body("-5")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(postExpense("""
                {"description":"Lunch","expenseDate":"2026-08-02","payerMemberId":"%s","idempotencyKey":"k1"}"""
                .formatted(payerId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Enter the amount in cents."));
        verify(service, never()).create(any(), any(), any());
    }

    @Test
    @DisplayName("POST expenses returns 400 for a fractional, text or oversized amount (no rounding)")
    @WithMockUser
    void create_NotWholeCents_Returns400() throws Exception {
        mockMvc.perform(postExpense(body("10.5")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("whole number of cents")));
        mockMvc.perform(postExpense(body("\"100\"")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("whole number of cents")));
        mockMvc.perform(postExpense(body("99999999999999999999")))
                .andExpect(status().isBadRequest());
        verify(service, never()).create(any(), any(), any());
    }

    // US-009 / FR-008 replaces the Iteration 1 SC-011 rejection: custom splits are now accepted
    // when splitMode is CUSTOM, and every inconsistent entry is blocked with a clear 400.

    private String customBody(String extraFields) {
        return """
                {"description":"Dinner","amountCents":500,"expenseDate":"2026-08-02",
                 "payerMemberId":"%s","idempotencyKey":"k1"%s}""".formatted(payerId, extraFields);
    }

    private String customFields(String shareJson) {
        return """
                ,"splitMode":"CUSTOM","splits":[{"memberId":"%s","shareCents":%s}]""".formatted(payerId, shareJson);
    }

    @Test
    @DisplayName("POST expenses accepts splitMode CUSTOM with splits and passes them to the service")
    @WithMockUser
    void create_CustomSplit_Returns201() throws Exception {
        when(service.create(any(), any(), any()))
                .thenReturn(new ExpenseService.CreateResult(response(), true));

        mockMvc.perform(postExpense(customBody(customFields("500"))))
                .andExpect(status().isCreated());

        org.mockito.ArgumentCaptor<com.onetrip.dto.CreateExpenseRequest> captor =
                org.mockito.ArgumentCaptor.forClass(com.onetrip.dto.CreateExpenseRequest.class);
        verify(service).create(any(), any(), captor.capture());
        org.junit.jupiter.api.Assertions.assertEquals(
                com.onetrip.dto.CreateExpenseRequest.SplitMode.CUSTOM, captor.getValue().splitMode());
        org.junit.jupiter.api.Assertions.assertEquals(1, captor.getValue().splits().size());
        org.junit.jupiter.api.Assertions.assertEquals(500L, captor.getValue().splits().get(0).shareCents());
    }

    @Test
    @DisplayName("POST expenses defaults to EVEN when splitMode is missing or EVEN")
    @WithMockUser
    void create_NoSplitMode_DefaultsToEven() throws Exception {
        when(service.create(any(), any(), any()))
                .thenReturn(new ExpenseService.CreateResult(response(), true));

        mockMvc.perform(postExpense(customBody(""))).andExpect(status().isCreated());
        mockMvc.perform(postExpense(customBody(",\"splitMode\":\"EVEN\""))).andExpect(status().isCreated());
    }

    @Test
    @DisplayName("POST expenses returns 400 when splits are sent without splitMode CUSTOM")
    @WithMockUser
    void create_SplitsWithoutCustomMode_Returns400() throws Exception {
        String splitsOnly = ",\"splits\":[{\"memberId\":\"" + payerId + "\",\"shareCents\":500}]";
        mockMvc.perform(postExpense(customBody(splitsOnly)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("splitMode CUSTOM")));
        mockMvc.perform(postExpense(customBody(",\"splitMode\":\"EVEN\"" + splitsOnly)))
                .andExpect(status().isBadRequest());
        verify(service, never()).create(any(), any(), any());
    }

    @Test
    @DisplayName("POST expenses returns 400 when splitMode CUSTOM has no splits or an empty list")
    @WithMockUser
    void create_CustomWithoutSplits_Returns400() throws Exception {
        mockMvc.perform(postExpense(customBody(",\"splitMode\":\"CUSTOM\"")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("at least one member")));
        mockMvc.perform(postExpense(customBody(",\"splitMode\":\"CUSTOM\",\"splits\":[]")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("at least one member")));
        verify(service, never()).create(any(), any(), any());
    }

    @Test
    @DisplayName("POST expenses returns 400 for a custom amount that is zero, negative, missing or not whole cents")
    @WithMockUser
    void create_BadCustomShare_Returns400() throws Exception {
        mockMvc.perform(postExpense(customBody(customFields("0"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("greater than zero")));
        mockMvc.perform(postExpense(customBody(customFields("-5"))))
                .andExpect(status().isBadRequest());
        mockMvc.perform(postExpense(customBody(customFields("12.5"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("whole number of cents")));
        mockMvc.perform(postExpense(customBody(customFields("\"500\""))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("whole number of cents")));
        mockMvc.perform(postExpense(customBody(
                ",\"splitMode\":\"CUSTOM\",\"splits\":[{\"memberId\":\"" + payerId + "\"}]")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("in cents")));
        verify(service, never()).create(any(), any(), any());
    }

    @Test
    @DisplayName("POST expenses returns 400 for a split entry without a member")
    @WithMockUser
    void create_SplitWithoutMember_Returns400() throws Exception {
        mockMvc.perform(postExpense(customBody(
                ",\"splitMode\":\"CUSTOM\",\"splits\":[{\"shareCents\":500}]")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("Pick a member")));
        verify(service, never()).create(any(), any(), any());
    }

    @Test
    @DisplayName("POST expenses returns 400 for unknown fields, a dollar field in splits, or an unknown splitMode")
    @WithMockUser
    void create_UnknownFields_Returns400() throws Exception {
        mockMvc.perform(postExpense(customBody(",\"excludedMemberIds\":[]")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("splitMode and splits")));
        mockMvc.perform(postExpense(customBody(
                ",\"splitMode\":\"CUSTOM\",\"splits\":[{\"memberId\":\"" + payerId + "\",\"shareDollars\":5.00}]")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(postExpense(customBody(",\"splitMode\":\"PERCENT\"")))
                .andExpect(status().isBadRequest());
        verify(service, never()).create(any(), any(), any());
    }

    @Test
    @DisplayName("POST expenses returns the service's plain-language 400 for a sum mismatch")
    @WithMockUser
    void create_CustomSplitRejectedByService_Returns400() throws Exception {
        when(service.create(any(), any(), any())).thenThrow(new InvalidExpenseRequestException(
                "The custom amounts add up to $4.00 but the expense is $5.00. "
                        + "Change the amounts in splits so they add up to the expense total."));

        mockMvc.perform(postExpense(customBody(customFields("400"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("add up to $4.00")));
    }

    @Test
    @DisplayName("POST expenses returns 400 for an unreadable date, id or body")
    @WithMockUser
    void create_UnreadableBody_Returns400() throws Exception {
        mockMvc.perform(postExpense("""
                {"description":"Dinner","amountCents":500,"expenseDate":"tomorrow",
                 "payerMemberId":"%s","idempotencyKey":"k1"}""".formatted(payerId)))
                .andExpect(status().isBadRequest());
        mockMvc.perform(postExpense("""
                {"description":"Dinner","amountCents":500,"expenseDate":"2026-08-02",
                 "payerMemberId":"not-a-uuid","idempotencyKey":"k1"}"""))
                .andExpect(status().isBadRequest());
        mockMvc.perform(postExpense("{not json"))
                .andExpect(status().isBadRequest());
        verify(service, never()).create(any(), any(), any());
    }

    @Test
    @DisplayName("POST expenses returns 404 for a payer who is not on the trip")
    @WithMockUser
    void create_PayerNotFound_Returns404() throws Exception {
        when(service.create(any(), any(), any())).thenThrow(new PayerNotFoundException());

        mockMvc.perform(postExpense(body("500")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value(containsString("payer")));
    }

        @Test
    @DisplayName("POST expenses returns 404 for a missing trip and 403 for a non-member")
    @WithMockUser
    void create_NotFound_And_Forbidden() throws Exception {
        org.mockito.Mockito.doThrow(new TripNotFoundException()).when(service).create(any(), any(), any());
        mockMvc.perform(postExpense(body("500"))).andExpect(status().isNotFound());

        org.mockito.Mockito.doThrow(new AccessDeniedException("not a member")).when(service).create(any(), any(), any());
        mockMvc.perform(postExpense(body("500"))).andExpect(status().isForbidden());
    }


   @Test
    @DisplayName("GET expenses returns 200 with paginated expenses")
    @WithMockUser
    void getExpensesReturns200WithPaginatedExpenses() throws Exception {
        UUID expenseId = UUID.randomUUID();
        ExpenseResponse item = new ExpenseResponse(
                expenseId, tripId, "Train tickets", 4500L,
                LocalDate.of(2026, 11, 12), payerId,
                List.of(new ExpenseResponse.Split(payerId, 4500L)),
                Instant.now());

        when(service.list(eq(tripId), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(item), PageRequest.of(0, 20), 1));

        mockMvc.perform(get("/api/v1/trips/{id}/expenses", tripId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(expenseId.toString()))
                .andExpect(jsonPath("$.content[0].description").value("Train tickets"))
                .andExpect(jsonPath("$.content[0].amountCents").value(4500))
                .andExpect(jsonPath("$.content[0].splits[0].shareCents").value(4500))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    @DisplayName("GET expenses returns 404 for a missing trip and 403 for a non-member")
    @WithMockUser
    void getExpensesReturns404And403() throws Exception {
        when(service.list(eq(tripId), any(), any(Pageable.class)))
                .thenThrow(new TripNotFoundException());
        mockMvc.perform(get("/api/v1/trips/{id}/expenses", tripId))
                .andExpect(status().isNotFound());

        when(service.list(eq(tripId), any(), any(Pageable.class)))
                .thenThrow(new AccessDeniedException("not a member"));
        mockMvc.perform(get("/api/v1/trips/{id}/expenses", tripId))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("DELETE expense returns 204 with no body")
    @WithMockUser
    void delete_Returns204() throws Exception {
        UUID expenseId = UUID.randomUUID();

        mockMvc.perform(delete("/api/v1/trips/{id}/expenses/{expenseId}", tripId, expenseId).with(csrf()))
                .andExpect(status().isNoContent());

        verify(service).delete(eq(tripId), eq(expenseId), any());
    }

    @Test
    @DisplayName("DELETE expense returns 403 when someone else added it and 404 when it does not exist")
    @WithMockUser
    void delete_Returns403And404() throws Exception {
        UUID expenseId = UUID.randomUUID();

        doThrow(new AccessDeniedException("Only the person who added this expense can delete it"))
                .when(service).delete(eq(tripId), eq(expenseId), any());
        mockMvc.perform(delete("/api/v1/trips/{id}/expenses/{expenseId}", tripId, expenseId).with(csrf()))
                .andExpect(status().isForbidden());

        doThrow(new ExpenseNotFoundException())
                .when(service).delete(eq(tripId), eq(expenseId), any());
        mockMvc.perform(delete("/api/v1/trips/{id}/expenses/{expenseId}", tripId, expenseId).with(csrf()))
                .andExpect(status().isNotFound());
    }
}
