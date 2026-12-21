package com.onetrip.service;

import com.onetrip.dto.CalendarEventPageResponse;
import com.onetrip.dto.CalendarEventResponse;
import com.onetrip.dto.CreateCalendarEventRequest;
import com.onetrip.exception.InvalidCalendarEventException;
import com.onetrip.exception.TripNotFoundException;
import com.onetrip.model.CalendarEvent;
import com.onetrip.model.TripEntity;
import com.onetrip.repository.CalendarEventRepository;
import com.onetrip.repository.TripRepository;
import com.onetrip.security.MembershipAuthorization;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.UUID;

/** US-013 / FR-013, FR-014: shared trip calendar. */
@Service
public class CalendarEventService {

    public static final int DEFAULT_PAGE_SIZE = 50;
    public static final int MAX_PAGE_SIZE = 100;

    // Chronological, with stable tie-breakers so paging never skips or repeats an event.
    private static final Sort CHRONOLOGICAL = Sort.by("startAt", "endAt", "id");

    private final CalendarEventRepository eventRepository;
    private final TripRepository tripRepository;
    private final MembershipAuthorization membershipAuthorization;
    private final Clock clock;

    @Autowired
    public CalendarEventService(CalendarEventRepository eventRepository,
                                TripRepository tripRepository,
                                MembershipAuthorization membershipAuthorization) {
        this(eventRepository, tripRepository, membershipAuthorization, Clock.systemUTC());
    }

    CalendarEventService(CalendarEventRepository eventRepository,
                         TripRepository tripRepository,
                         MembershipAuthorization membershipAuthorization,
                         Clock clock) {
        this.eventRepository = eventRepository;
        this.tripRepository = tripRepository;
        this.membershipAuthorization = membershipAuthorization;
        this.clock = clock;
    }

    /** Membership is checked before any trip data is read. One save, so a rejected event writes nothing. */
    @Transactional
    public CalendarEventResponse create(UUID tripId, UUID userId, CreateCalendarEventRequest request) {
        membershipAuthorization.requireActiveMember(userId, tripId);
        TripEntity trip = tripRepository.findById(tripId).orElseThrow(TripNotFoundException::new);

        CalendarEvent event = CalendarEvent.create(
                tripId,
                request.title(),
                request.startAt() == null ? null : request.startAt().toInstant(),
                request.endAt() == null ? null : request.endAt().toInstant(),
                request.location(),
                request.notes(),
                userId,
                trip.getStartDate(),
                trip.getEndDate(),
                clock.instant());

        return CalendarEventResponse.fromEntity(eventRepository.save(event));
    }

    @Transactional(readOnly = true)
    public CalendarEventPageResponse list(UUID tripId, UUID userId, int page, int size) {
        membershipAuthorization.requireActiveMember(userId, tripId);
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new InvalidCalendarEventException("page",
                    "Use a page of 0 or more and a size from 1 to " + MAX_PAGE_SIZE + ".");
        }
        Page<CalendarEvent> events = eventRepository.findByTripId(tripId, PageRequest.of(page, size, CHRONOLOGICAL));
        return new CalendarEventPageResponse(
                events.getContent().stream().map(CalendarEventResponse::fromEntity).toList(),
                events.getNumber(), events.getSize(), events.getTotalElements(), events.getTotalPages());
    }
}
