package com.onetrip.model;

import com.onetrip.exception.InvalidCalendarEventException;
import jakarta.persistence.*;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

/** US-013 / FR-013, FR-014: an activity on a trip's shared calendar. */
@Entity
@Table(name = "calendar_events", indexes = @Index(columnList = "trip_id, start_at"))
public class CalendarEvent {

    public static final int TITLE_MAX = 100;
    public static final int LOCATION_MAX = 150;
    public static final int NOTES_MAX = 1000;

    /**
     * Zone that decides which calendar day an event falls on. Eastern time (not a fixed EST offset)
     * so daylight saving is handled. Team decision; keep in one place.
     */
    public static final ZoneId TRIP_ZONE = ZoneId.of("America/Toronto");

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "trip_id", nullable = false, updatable = false)
    private UUID tripId;

    @Column(nullable = false, length = TITLE_MAX)
    private String title;

    @Column(name = "start_at", nullable = false)
    private Instant startAt;

    @Column(name = "end_at", nullable = false)
    private Instant endAt;

    @Column(length = LOCATION_MAX)
    private String location;

    @Column(length = NOTES_MAX)
    private String notes;

    @Column(name = "created_by", nullable = false, updatable = false)
    private UUID createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected CalendarEvent() {
        // Required by JPA
    }

    private CalendarEvent(UUID tripId, String title, Instant startAt, Instant endAt,
                          String location, String notes, UUID createdBy, Instant createdAt) {
        this.tripId = tripId;
        this.title = title;
        this.startAt = startAt;
        this.endAt = endAt;
        this.location = location;
        this.notes = notes;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
    }

    /**
     * Builds a valid event or throws {@link InvalidCalendarEventException}.
     * Trip dates are enforced only when both are defined (FR-013).
     */
    public static CalendarEvent create(UUID tripId, String title, Instant startAt, Instant endAt,
                                       String location, String notes, UUID createdBy,
                                       LocalDate tripStart, LocalDate tripEnd, Instant now) {
        if (title == null || title.isBlank()) {
            throw new InvalidCalendarEventException("title", "Give the event a title.");
        }
        if (startAt == null || endAt == null) {
            throw new InvalidCalendarEventException("startAt", "Add a start and end time for the event.");
        }
        if (!endAt.isAfter(startAt)) {
            throw new InvalidCalendarEventException("endAt", "The event must end after it starts.");
        }
        requireWithinTrip(startAt, endAt, tripStart, tripEnd);
        return new CalendarEvent(tripId, title.trim(), startAt, endAt, blankToNull(location),
                blankToNull(notes), createdBy, now);
    }

    /**
     * The whole interval must lie inside the trip, from the start of the first day to the end of the
     * last day in {@link #TRIP_ZONE}. An event ending exactly at midnight after the last day is allowed.
     */
    static void requireWithinTrip(Instant startAt, Instant endAt, LocalDate tripStart, LocalDate tripEnd) {
        if (tripStart == null || tripEnd == null) {
            return;
        }
        Instant windowStart = tripStart.atStartOfDay(TRIP_ZONE).toInstant();
        Instant windowEnd = tripEnd.plusDays(1).atStartOfDay(TRIP_ZONE).toInstant();
        if (startAt.isBefore(windowStart) || endAt.isAfter(windowEnd)) {
            throw new InvalidCalendarEventException("startAt",
                    "This event falls outside the trip dates (" + tripStart + " to " + tripEnd
                            + "). Pick a day within the trip.");
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    public UUID getId() {
        return id;
    }

    public UUID getTripId() {
        return tripId;
    }

    public String getTitle() {
        return title;
    }

    public Instant getStartAt() {
        return startAt;
    }

    public Instant getEndAt() {
        return endAt;
    }

    public String getLocation() {
        return location;
    }

    public String getNotes() {
        return notes;
    }

    public UUID getCreatedBy() {
        return createdBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
