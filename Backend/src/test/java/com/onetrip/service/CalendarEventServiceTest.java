package com.onetrip.service;

import com.onetrip.dto.CalendarEventPageResponse;
import com.onetrip.dto.CalendarEventResponse;
import com.onetrip.dto.CreateCalendarEventRequest;
import com.onetrip.exception.AccessDeniedException;
import com.onetrip.exception.InvalidCalendarEventException;
import com.onetrip.exception.TripNotFoundException;
import com.onetrip.model.CalendarEvent;
import com.onetrip.model.TripEntity;
import com.onetrip.repository.CalendarEventRepository;
import com.onetrip.repository.TripRepository;
import com.onetrip.security.MembershipAuthorization;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// US-013 / FR-013 / AC-016, AC-017 / SC-013, SC-014
@ExtendWith(MockitoExtension.class)
@SuppressWarnings("null")
class CalendarEventServiceTest {

    private static final Instant NOW = Instant.parse("2026-07-01T12:00:00Z");

    @Mock
    private CalendarEventRepository eventRepository;
    @Mock
    private TripRepository tripRepository;
    @Mock
    private MembershipAuthorization authorization;

    private CalendarEventService service;
    private final UUID tripId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new CalendarEventService(eventRepository, tripRepository, authorization,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private TripEntity trip(LocalDate start, LocalDate end) {
        return new TripEntity("Cabin", "Muskoka", start, end);
    }

    private CreateCalendarEventRequest request(String start, String end) {
        return new CreateCalendarEventRequest("Dinner", OffsetDateTime.parse(start), OffsetDateTime.parse(end),
                "Old Port", "Reserve a table");
    }

    @Test
    @DisplayName("an active member creates an event inside the trip (AC-016)")
    void create_ValidEvent_IsSaved() {
        when(tripRepository.findById(tripId))
                .thenReturn(Optional.of(trip(LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 4))));
        when(eventRepository.save(any(CalendarEvent.class))).thenAnswer(i -> i.getArgument(0));

        CalendarEventResponse response = service.create(tripId, userId,
                request("2026-08-02T19:00:00-04:00", "2026-08-02T21:00:00-04:00"));

        assertThat(response.title()).isEqualTo("Dinner");
        assertThat(response.createdBy()).isEqualTo(userId);
        assertThat(response.tripId()).isEqualTo(tripId);
        assertThat(response.startAt()).isEqualTo(Instant.parse("2026-08-02T23:00:00Z"));
        verify(authorization).requireActiveMember(userId, tripId);
    }

    @Test
    @DisplayName("an event outside the trip dates is rejected and nothing is saved (AC-017)")
    void create_OutsideTrip_WritesNothing() {
        when(tripRepository.findById(tripId))
                .thenReturn(Optional.of(trip(LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 4))));

        assertThatThrownBy(() -> service.create(tripId, userId,
                request("2026-08-09T19:00:00-04:00", "2026-08-09T21:00:00-04:00")))
                .isInstanceOf(InvalidCalendarEventException.class);

        verify(eventRepository, never()).save(any());
    }

    @Test
    @DisplayName("an event with end before start is rejected and nothing is saved")
    void create_EndBeforeStart_WritesNothing() {
        when(tripRepository.findById(tripId)).thenReturn(Optional.of(trip(null, null)));

        assertThatThrownBy(() -> service.create(tripId, userId,
                request("2026-08-02T21:00:00-04:00", "2026-08-02T19:00:00-04:00")))
                .isInstanceOf(InvalidCalendarEventException.class);

        verify(eventRepository, never()).save(any());
    }

    @Test
    @DisplayName("a trip without dates accepts any event")
    void create_TripWithoutDates_IsAccepted() {
        when(tripRepository.findById(tripId)).thenReturn(Optional.of(trip(null, null)));
        when(eventRepository.save(any(CalendarEvent.class))).thenAnswer(i -> i.getArgument(0));

        assertThat(service.create(tripId, userId,
                request("2030-01-01T10:00:00-05:00", "2030-01-01T11:00:00-05:00"))).isNotNull();
    }

    @Test
    @DisplayName("a non-member is rejected before any trip data is read (US-007)")
    void create_NonMember_IsDeniedBeforeDataAccess() {
        doThrow(new AccessDeniedException("not a member")).when(authorization).requireActiveMember(userId, tripId);

        assertThatThrownBy(() -> service.create(tripId, userId,
                request("2026-08-02T19:00:00-04:00", "2026-08-02T21:00:00-04:00")))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> service.list(tripId, userId, 0, 50)).isInstanceOf(AccessDeniedException.class);

        verify(tripRepository, never()).findById(any());
        verify(eventRepository, never()).save(any());
        verify(eventRepository, never()).findByTripId(any(), any());
    }

    @Test
    @DisplayName("a missing trip returns not found")
    void create_MissingTrip_IsNotFound() {
        when(tripRepository.findById(tripId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(tripId, userId,
                request("2026-08-02T19:00:00-04:00", "2026-08-02T21:00:00-04:00")))
                .isInstanceOf(TripNotFoundException.class);
    }

    @Test
    @DisplayName("list is scoped to the trip and ordered chronologically with stable tie-breakers (AC-016)")
    void list_IsChronologicalAndTripScoped() {
        CalendarEvent event = CalendarEvent.create(tripId, "Dinner", Instant.parse("2026-08-02T23:00:00Z"),
                Instant.parse("2026-08-03T01:00:00Z"), null, null, userId, null, null, NOW);
        when(eventRepository.findByTripId(any(UUID.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(event), PageRequest.of(0, 50), 1));

        CalendarEventPageResponse page = service.list(tripId, userId, 0, 50);

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(eventRepository).findByTripId(any(UUID.class), pageable.capture());
        assertThat(pageable.getValue().getSort().stream().map(o -> o.getProperty()).toList())
                .containsExactly("startAt", "endAt", "id");
        assertThat(page.content()).hasSize(1);
        assertThat(page.totalElements()).isEqualTo(1);
    }

    @Test
    @DisplayName("an out-of-range page or size is rejected")
    void list_InvalidPaging_IsRejected() {
        assertThatThrownBy(() -> service.list(tripId, userId, -1, 50)).isInstanceOf(InvalidCalendarEventException.class);
        assertThatThrownBy(() -> service.list(tripId, userId, 0, 0)).isInstanceOf(InvalidCalendarEventException.class);
        assertThatThrownBy(() -> service.list(tripId, userId, 0, 101)).isInstanceOf(InvalidCalendarEventException.class);
        verify(eventRepository, never()).findByTripId(any(), any());
    }

    @SuppressWarnings("unused")
    private Page<CalendarEvent> unused() {
        return Page.empty();
    }
}
