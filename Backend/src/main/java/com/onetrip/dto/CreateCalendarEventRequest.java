package com.onetrip.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.OffsetDateTime;

/** POST /api/v1/trips/{tripId}/events request (interfaces.md, Calendar). */
public record CreateCalendarEventRequest(
        @NotBlank(message = "Give the event a title.")
        @Size(max = 100, message = "Keep the title under 100 characters.")
        String title,

        @NotNull(message = "Add a start time for the event.")
        OffsetDateTime startAt,

        @NotNull(message = "Add an end time for the event.")
        OffsetDateTime endAt,

        @Size(max = 150, message = "Keep the location under 150 characters.")
        String location,

        @Size(max = 1000, message = "Keep the notes under 1000 characters.")
        String notes
) {
}
