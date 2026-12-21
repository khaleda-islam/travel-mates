package com.onetrip.service;

import com.onetrip.dto.CreateEventWithExpenseRequest;
import com.onetrip.model.MembershipEntity;
import com.onetrip.model.MembershipRole;
import com.onetrip.model.MembershipStatus;
import com.onetrip.model.ExpenseSplit;
import com.onetrip.model.TripEntity;
import com.onetrip.repository.CalendarEventRepository;
import com.onetrip.repository.ExpenseRepository;
import com.onetrip.repository.ExpenseSplitRepository;
import com.onetrip.repository.MembershipRepository;
import com.onetrip.repository.TripRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;

@SpringBootTest
class EventCostTransactionIntegrationTest {

    @Autowired private EventCostService service;
    @Autowired private TripRepository tripRepository;
    @Autowired private MembershipRepository membershipRepository;
    @Autowired private CalendarEventRepository eventRepository;
    @Autowired private ExpenseRepository expenseRepository;
    @Autowired private EntityManager entityManager;
    @Autowired private JdbcTemplate jdbcTemplate;

    @MockBean
    private ExpenseSplitRepository splitRepository;

    @Test
    void splitPersistenceFailureRollsBackEventAndExpense() {
        UUID userId = UUID.randomUUID();
        TripEntity trip = tripRepository.saveAndFlush(new TripEntity(
                "Rollback trip",
                "Muskoka",
                LocalDate.of(2026, 8, 1),
                LocalDate.of(2026, 8, 4)));
        MembershipEntity membership = membershipRepository.saveAndFlush(new MembershipEntity(
                trip.getId(),
                userId,
                MembershipRole.MEMBER,
                MembershipStatus.ACTIVE));
        membershipRepository.saveAndFlush(new MembershipEntity(
                trip.getId(),
                UUID.randomUUID(),
                MembershipRole.MEMBER,
                MembershipStatus.ACTIVE));
        UUID payerMemberId = membership.getId();

        CreateEventWithExpenseRequest request = new CreateEventWithExpenseRequest(
                "Dinner",
                OffsetDateTime.parse("2026-08-02T19:00:00-04:00"),
                OffsetDateTime.parse("2026-08-02T21:00:00-04:00"),
                "Old Port",
                "Reserve a table",
                "Shared dinner",
                18000L,
                LocalDate.of(2026, 8, 2),
                payerMemberId,
                "rollback-" + UUID.randomUUID());

        AtomicReference<UUID> attemptedExpenseId = new AtomicReference<>();
        doAnswer(invocation -> {
            assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isTrue();
            entityManager.flush();
            assertThat(jdbcTemplate.queryForObject(
                    "select count(*) from calendar_events where trip_id = ?",
                    Long.class,
                    trip.getId())).isEqualTo(1L);
            assertThat(jdbcTemplate.queryForObject(
                    "select count(*) from expenses where trip_id = ? and idempotency_key = ?",
                    Long.class,
                    trip.getId(),
                    request.idempotencyKey())).isEqualTo(1L);
            Iterable<ExpenseSplit> splits = invocation.getArgument(0);
            ExpenseSplit firstSplit = splits.iterator().next();
            attemptedExpenseId.set(firstSplit.getExpenseId());
            jdbcTemplate.update(
                    "insert into expense_splits (id, expense_id, member_id, share_cents) values (?, ?, ?, ?)",
                    UUID.randomUUID(),
                    firstSplit.getExpenseId(),
                    firstSplit.getMemberId(),
                    firstSplit.getShareCents());
            assertThat(jdbcTemplate.queryForObject(
                    "select count(*) from expense_splits where expense_id = ?",
                    Long.class,
                    firstSplit.getExpenseId())).isEqualTo(1L);
            throw new IllegalStateException("Simulated split persistence failure");
        }).when(splitRepository).saveAll(any());

        assertThatThrownBy(() -> service.create(trip.getId(), userId, request))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Simulated split persistence failure");

        entityManager.clear();
        assertThat(eventRepository.findByTripId(trip.getId(), org.springframework.data.domain.PageRequest.of(0, 10))
                .getContent()).isEmpty();
        assertThat(expenseRepository.findAllByTripIdOrderByExpenseDateAscCreatedAtAsc(trip.getId())).isEmpty();
        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from expense_splits where expense_id = ?",
                Long.class,
                attemptedExpenseId.get())).isZero();
        verify(splitRepository).saveAll(any());
    }
}
