package com.onetrip.dto;

import com.onetrip.model.CalendarEvent;

import java.time.Instant;
import java.util.UUID;

public record CalendarEventResponse(
        UUID id,
        UUID tripId,
        String title,
        Instant startAt,
        Instant endAt,
        String location,
        String notes,
        UUID createdBy,
        Instant createdAt
) {
    public static CalendarEventResponse fromEntity(CalendarEvent event) {
        return new CalendarEventResponse(event.getId(), event.getTripId(), event.getTitle(),
                event.getStartAt(), event.getEndAt(), event.getLocation(), event.getNotes(),
                event.getCreatedBy(), event.getCreatedAt());
    }
}
