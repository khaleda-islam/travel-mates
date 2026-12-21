package com.onetrip.controller;

import com.onetrip.dto.CalendarEventPageResponse;
import com.onetrip.dto.CalendarEventResponse;
import com.onetrip.dto.CreateCalendarEventRequest;
import com.onetrip.dto.CreateEventWithExpenseRequest;
import com.onetrip.dto.EventWithExpenseResponse;
import com.onetrip.service.CalendarEventService;
import com.onetrip.service.EventCostService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** US-013: shared calendar endpoints. */
@RestController
@RequestMapping("/api/v1/trips/{tripId}")
public class CalendarController {

    private final CalendarEventService calendarEventService;
    private final EventCostService eventCostService;

    public CalendarController(CalendarEventService calendarEventService,
                              EventCostService eventCostService) {
        this.calendarEventService = calendarEventService;
        this.eventCostService = eventCostService;
    }

    /** US-014: atomically creates a calendar event and an equal-split expense. */
    @PostMapping("/events-with-expense")
    public ResponseEntity<EventWithExpenseResponse> createEventWithExpense(
            @PathVariable UUID tripId,
            @Valid @RequestBody CreateEventWithExpenseRequest request,
            @AuthenticationPrincipal UUID currentUserId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(eventCostService.create(tripId, currentUserId, request));
    }

    @PostMapping("/events")
    public ResponseEntity<CalendarEventResponse> create(
            @PathVariable UUID tripId,
            @Valid @RequestBody CreateCalendarEventRequest request,
            @AuthenticationPrincipal UUID currentUserId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(calendarEventService.create(tripId, currentUserId, request));
    }

    @GetMapping("/events")
    public ResponseEntity<CalendarEventPageResponse> list(
            @PathVariable UUID tripId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "" + CalendarEventService.DEFAULT_PAGE_SIZE) int size,
            @AuthenticationPrincipal UUID currentUserId) {
        return ResponseEntity.ok(calendarEventService.list(tripId, currentUserId, page, size));
    }
}
