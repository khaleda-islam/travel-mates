package com.onetrip.service;

import com.onetrip.dto.CreateEventWithExpenseRequest;
import com.onetrip.dto.EventWithExpenseResponse;
import com.onetrip.exception.PayerNotFoundException;
import com.onetrip.model.CalendarEvent;
import com.onetrip.model.Expense;
import com.onetrip.model.MembershipEntity;
import com.onetrip.model.MembershipRole;
import com.onetrip.model.MembershipStatus;
import com.onetrip.model.TripEntity;
import com.onetrip.repository.CalendarEventRepository;
import com.onetrip.repository.ExpenseRepository;
import com.onetrip.repository.ExpenseSplitRepository;
import com.onetrip.repository.MembershipRepository;
import com.onetrip.repository.TripRepository;
import com.onetrip.security.MembershipAuthorization;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EventCostServiceTest {

    private static final Instant NOW = Instant.parse("2026-07-01T12:00:00Z");

    @Mock private CalendarEventRepository eventRepository;
    @Mock private ExpenseRepository expenseRepository;
    @Mock private ExpenseSplitRepository splitRepository;
    @Mock private MembershipRepository membershipRepository;
    @Mock private TripRepository tripRepository;
    @Mock private MembershipAuthorization authorization;

    private EventCostService service;
    private final UUID tripId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new EventCostService(eventRepository, expenseRepository, splitRepository,
                membershipRepository, tripRepository, authorization,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private CreateEventWithExpenseRequest request(UUID payerMemberId) {
        return new CreateEventWithExpenseRequest(
                "Dinner",
                OffsetDateTime.parse("2026-08-02T19:00:00-04:00"),
                OffsetDateTime.parse("2026-08-02T21:00:00-04:00"),
                "Old Port",
                "Reserve a table",
                "Shared dinner",
                18000L,
                LocalDate.of(2026, 8, 2),
                payerMemberId,
                "combined-request-" + UUID.randomUUID());
    }

    @Test
    void createsEventAndEqualSplitExpenseAtomically() {
        UUID payerMemberId = UUID.randomUUID();
        TripEntity trip = new TripEntity("Cabin", "Muskoka",
                LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 4));
        MembershipEntity payer = new MembershipEntity(tripId, payerMemberId,
                MembershipRole.MEMBER, MembershipStatus.ACTIVE);
        payer.setId(payerMemberId);

        when(tripRepository.findByIdForUpdate(tripId)).thenReturn(Optional.of(trip));
        when(expenseRepository.findByTripIdAndCreatedByAndIdempotencyKey(any(), any(), any()))
                .thenReturn(Optional.empty());
        when(membershipRepository.findByTripIdAndStatusOrderByJoinedAtAscIdAsc(tripId, MembershipStatus.ACTIVE))
                .thenReturn(List.of(payer));
        when(eventRepository.save(any(CalendarEvent.class))).thenAnswer(i -> i.getArgument(0));
        when(expenseRepository.save(any(Expense.class))).thenAnswer(i -> {
            Expense expense = i.getArgument(0);
            expense.setId(UUID.randomUUID());
            return expense;
        });
        when(splitRepository.saveAll(any())).thenAnswer(i -> i.getArgument(0));

        EventWithExpenseResponse response = service.create(tripId, userId, request(payerMemberId));

        assertThat(response.event().title()).isEqualTo("Dinner");
        assertThat(response.expense().amountCents()).isEqualTo(18000L);
        assertThat(response.expense().splits()).hasSize(1);
        assertThat(response.expense().splits().getFirst().shareCents()).isEqualTo(18000L);
        verify(authorization).requireActiveMember(userId, tripId);
    }

    @Test
    void rejectsPayerOutsideActiveMembershipBeforeWrites() {
        TripEntity trip = new TripEntity("Cabin", "Muskoka", null, null);
        UUID payerMemberId = UUID.randomUUID();

        when(tripRepository.findByIdForUpdate(tripId)).thenReturn(Optional.of(trip));
        when(expenseRepository.findByTripIdAndCreatedByAndIdempotencyKey(any(), any(), any()))
                .thenReturn(Optional.empty());
        when(membershipRepository.findByTripIdAndStatusOrderByJoinedAtAscIdAsc(tripId, MembershipStatus.ACTIVE))
                .thenReturn(List.of());

        assertThatThrownBy(() -> service.create(tripId, userId, request(payerMemberId)))
                .isInstanceOf(PayerNotFoundException.class);
    }

    @Test
    void splitFailurePropagatesAndDoesNotReturnACombinedSuccess() {
        UUID payerMemberId = UUID.randomUUID();
        TripEntity trip = new TripEntity("Cabin", "Muskoka", null, null);
        MembershipEntity payer = new MembershipEntity(tripId, payerMemberId,
                MembershipRole.MEMBER, MembershipStatus.ACTIVE);
        payer.setId(payerMemberId);

        when(tripRepository.findByIdForUpdate(tripId)).thenReturn(Optional.of(trip));
        when(expenseRepository.findByTripIdAndCreatedByAndIdempotencyKey(any(), any(), any()))
                .thenReturn(Optional.empty());
        when(membershipRepository.findByTripIdAndStatusOrderByJoinedAtAscIdAsc(tripId, MembershipStatus.ACTIVE))
                .thenReturn(List.of(payer));
        when(eventRepository.save(any(CalendarEvent.class))).thenAnswer(i -> i.getArgument(0));
        when(expenseRepository.save(any(Expense.class))).thenAnswer(i -> {
            Expense expense = i.getArgument(0);
            expense.setId(UUID.randomUUID());
            return expense;
        });
        when(splitRepository.saveAll(any())).thenThrow(new IllegalStateException("split persistence failed"));

        assertThatThrownBy(() -> service.create(tripId, userId, request(payerMemberId)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("split persistence failed");
    }
}
