package com.onetrip.service;

import com.onetrip.dto.CreateEventWithExpenseRequest;
import com.onetrip.dto.EventWithExpenseResponse;
import com.onetrip.dto.CalendarEventResponse;
import com.onetrip.dto.ExpenseResponse;
import com.onetrip.exception.PayerNotFoundException;
import com.onetrip.exception.TripNotFoundException;
import com.onetrip.model.CalendarEvent;
import com.onetrip.model.Expense;
import com.onetrip.model.ExpenseSplit;
import com.onetrip.model.MembershipEntity;
import com.onetrip.model.MembershipStatus;
import com.onetrip.model.TripEntity;
import com.onetrip.repository.CalendarEventRepository;
import com.onetrip.repository.ExpenseRepository;
import com.onetrip.repository.ExpenseSplitRepository;
import com.onetrip.repository.MembershipRepository;
import com.onetrip.repository.TripRepository;
import com.onetrip.security.MembershipAuthorization;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** US-014: creates a calendar event and its equal-split expense in one transaction. */
@Service
public class EventCostService {

    private final CalendarEventRepository eventRepository;
    private final ExpenseRepository expenseRepository;
    private final ExpenseSplitRepository splitRepository;
    private final MembershipRepository membershipRepository;
    private final TripRepository tripRepository;
    private final MembershipAuthorization membershipAuthorization;
    private final Clock clock;

    @Autowired
    public EventCostService(CalendarEventRepository eventRepository,
                            ExpenseRepository expenseRepository,
                            ExpenseSplitRepository splitRepository,
                            MembershipRepository membershipRepository,
                            TripRepository tripRepository,
                            MembershipAuthorization membershipAuthorization) {
        this(eventRepository, expenseRepository, splitRepository, membershipRepository,
                tripRepository, membershipAuthorization, Clock.systemUTC());
    }

    EventCostService(CalendarEventRepository eventRepository,
                     ExpenseRepository expenseRepository,
                     ExpenseSplitRepository splitRepository,
                     MembershipRepository membershipRepository,
                     TripRepository tripRepository,
                     MembershipAuthorization membershipAuthorization,
                     Clock clock) {
        this.eventRepository = eventRepository;
        this.expenseRepository = expenseRepository;
        this.splitRepository = splitRepository;
        this.membershipRepository = membershipRepository;
        this.tripRepository = tripRepository;
        this.membershipAuthorization = membershipAuthorization;
        this.clock = clock;
    }

    @Transactional
    public EventWithExpenseResponse create(UUID tripId, UUID userId, CreateEventWithExpenseRequest request) {
        membershipAuthorization.requireActiveMember(userId, tripId);

        TripEntity trip = tripRepository.findByIdForUpdate(tripId)
                .orElseThrow(TripNotFoundException::new);

        CalendarEvent event = CalendarEvent.create(
                tripId,
                request.title(),
                request.startAt().toInstant(),
                request.endAt().toInstant(),
                request.location(),
                request.notes(),
                userId,
                trip.getStartDate(),
                trip.getEndDate(),
                clock.instant());

        String idempotencyKey = request.idempotencyKey().trim();
        Optional<Expense> existing = expenseRepository
                .findByTripIdAndCreatedByAndIdempotencyKey(tripId, userId, idempotencyKey);
        if (existing.isPresent()) {
            Expense original = existing.get();
            List<ExpenseSplit> splits = splitRepository.findByExpenseId(original.getId());
            return new EventWithExpenseResponse(null, ExpenseResponse.of(original, splits));
        }

        List<UUID> activeMemberIds = membershipRepository
                .findByTripIdAndStatusOrderByJoinedAtAscIdAsc(tripId, MembershipStatus.ACTIVE)
                .stream()
                .map(MembershipEntity::getId)
                .toList();
        if (!activeMemberIds.contains(request.payerMemberId())) {
            throw new PayerNotFoundException();
        }

        CalendarEvent savedEvent = eventRepository.save(event);

        Expense expense = expenseRepository.save(new Expense(
                tripId,
                request.description().trim(),
                request.amountCents(),
                request.expenseDate(),
                request.payerMemberId(),
                userId,
                idempotencyKey));

        List<ExpenseSplit> splits = expense.buildEqualSplits(activeMemberIds);
        expense.validateSplits(splits);
        List<ExpenseSplit> savedSplits = splitRepository.saveAll(splits);

        return new EventWithExpenseResponse(
                CalendarEventResponse.fromEntity(savedEvent),
                ExpenseResponse.of(expense, savedSplits));
    }
}
