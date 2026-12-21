package com.onetrip.model;

import com.onetrip.exception.InvalidCalendarEventException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// US-013 / FR-013, FR-014 / AC-016, AC-017 / SC-013, SC-014
class CalendarEventTest {

    private static final Instant NOW = Instant.parse("2026-07-01T12:00:00Z");
    private static final LocalDate TRIP_START = LocalDate.of(2026, 8, 1);
    private static final LocalDate TRIP_END = LocalDate.of(2026, 8, 4);

    // Wall-clock time in the trip zone (America/Toronto), so tests read like the user's calendar.
    private static Instant at(int month, int day, int hour, int minute) {
        return LocalDateTime.of(2026, month, day, hour, minute).atZone(CalendarEvent.TRIP_ZONE).toInstant();
    }

    private CalendarEvent create(String title, Instant start, Instant end, LocalDate tripStart, LocalDate tripEnd) {
        return CalendarEvent.create(UUID.randomUUID(), title, start, end, " Old Port ", "  bring cash ",
                UUID.randomUUID(), tripStart, tripEnd, NOW);
    }

    @Test
    @DisplayName("a valid event inside the trip is created with trimmed text")
    void validEvent_IsCreated() {
        CalendarEvent event = create("  Dinner ", at(8, 2, 19, 0), at(8, 2, 21, 0), TRIP_START, TRIP_END);

        assertThat(event.getTitle()).isEqualTo("Dinner");
        assertThat(event.getLocation()).isEqualTo("Old Port");
        assertThat(event.getNotes()).isEqualTo("bring cash");
        assertThat(event.getCreatedAt()).isEqualTo(NOW);
    }

    @Test
    @DisplayName("blank location and notes become null")
    void blankOptionalFields_BecomeNull() {
        CalendarEvent event = CalendarEvent.create(UUID.randomUUID(), "Walk", at(8, 2, 9, 0), at(8, 2, 10, 0),
                "  ", "", UUID.randomUUID(), TRIP_START, TRIP_END, NOW);

        assertThat(event.getLocation()).isNull();
        assertThat(event.getNotes()).isNull();
    }

    @Test
    @DisplayName("a blank title is rejected")
    void blankTitle_IsRejected() {
        assertThatThrownBy(() -> create("   ", at(8, 2, 9, 0), at(8, 2, 10, 0), TRIP_START, TRIP_END))
                .isInstanceOf(InvalidCalendarEventException.class)
                .hasMessageContaining("title");
    }

    @Test
    @DisplayName("an event must end after it starts (AC-017)")
    void endNotAfterStart_IsRejected() {
        assertThatThrownBy(() -> create("A", at(8, 2, 10, 0), at(8, 2, 10, 0), TRIP_START, TRIP_END))
                .isInstanceOf(InvalidCalendarEventException.class)
                .extracting(e -> ((InvalidCalendarEventException) e).getField()).isEqualTo("endAt");
        assertThatThrownBy(() -> create("A", at(8, 2, 11, 0), at(8, 2, 10, 0), TRIP_START, TRIP_END))
                .isInstanceOf(InvalidCalendarEventException.class);
    }

    @Test
    @DisplayName("an event on the first and last trip day is accepted (inclusive boundaries)")
    void boundaryDays_AreAccepted() {
        assertThat(create("First", at(8, 1, 0, 0), at(8, 1, 1, 0), TRIP_START, TRIP_END)).isNotNull();
        assertThat(create("Last", at(8, 4, 22, 0), at(8, 4, 23, 59), TRIP_START, TRIP_END)).isNotNull();
    }

    @Test
    @DisplayName("an event ending exactly at midnight after the last day is accepted")
    void endingAtMidnightAfterLastDay_IsAccepted() {
        assertThat(create("Late", at(8, 4, 22, 0), at(8, 5, 0, 0), TRIP_START, TRIP_END)).isNotNull();
    }

    @Test
    @DisplayName("an event before the trip or after it is rejected (SC-014)")
    void outsideTrip_IsRejected() {
        assertThatThrownBy(() -> create("Early", at(7, 31, 20, 0), at(7, 31, 22, 0), TRIP_START, TRIP_END))
                .isInstanceOf(InvalidCalendarEventException.class)
                .hasMessageContaining("outside the trip dates");
        assertThatThrownBy(() -> create("Late", at(8, 5, 9, 0), at(8, 5, 10, 0), TRIP_START, TRIP_END))
                .isInstanceOf(InvalidCalendarEventException.class);
    }

    @Test
    @DisplayName("an event that starts inside the trip but runs past it is rejected (whole interval must fit)")
    void intervalRunningPastTrip_IsRejected() {
        assertThatThrownBy(() -> create("Overnight", at(8, 4, 22, 0), at(8, 5, 2, 0), TRIP_START, TRIP_END))
                .isInstanceOf(InvalidCalendarEventException.class);
    }

    @Test
    @DisplayName("the trip day is judged in Eastern time, not UTC")
    void tripDayUsesEasternTime() {
        // 2026-08-04 23:30 Eastern is 2026-08-05 03:30 UTC: still the last trip day in Toronto.
        assertThat(create("Late dinner", at(8, 4, 23, 0), at(8, 4, 23, 30), TRIP_START, TRIP_END)).isNotNull();
        // 2026-07-31 23:30 Eastern is already 2026-08-01 03:30 UTC but is before the trip in Toronto.
        assertThatThrownBy(() -> create("Too early", at(7, 31, 23, 0), at(7, 31, 23, 30), TRIP_START, TRIP_END))
                .isInstanceOf(InvalidCalendarEventException.class);
    }

    @Test
    @DisplayName("daylight saving is handled: winter (EST) and summer (EDT) days both line up")
    void daylightSavingIsHandled() {
        LocalDate winter = LocalDate.of(2026, 1, 10);
        Instant start = LocalDateTime.of(2026, 1, 10, 0, 0).atZone(CalendarEvent.TRIP_ZONE).toInstant();
        assertThat(CalendarEvent.create(UUID.randomUUID(), "Ski", start, start.plusSeconds(3600), null, null,
                UUID.randomUUID(), winter, winter, NOW)).isNotNull();
    }

    @Test
    @DisplayName("no boundary check when the trip has no dates, or only one date")
    void tripWithoutBoundaries_SkipsCheck() {
        assertThat(create("Any", at(1, 1, 9, 0), at(1, 1, 10, 0), null, null)).isNotNull();
        assertThat(create("Any", at(1, 1, 9, 0), at(1, 1, 10, 0), TRIP_START, null)).isNotNull();
        assertThat(create("Any", at(1, 1, 9, 0), at(1, 1, 10, 0), null, TRIP_END)).isNotNull();
    }

    @Test
    @DisplayName("a single-day trip accepts events on that day only")
    void singleDayTrip() {
        LocalDate day = LocalDate.of(2026, 8, 2);
        assertThat(create("Brunch", at(8, 2, 10, 0), at(8, 2, 12, 0), day, day)).isNotNull();
        assertThatThrownBy(() -> create("Next day", at(8, 3, 10, 0), at(8, 3, 12, 0), day, day))
                .isInstanceOf(InvalidCalendarEventException.class);
    }
}
