package com.onetrip.service;

import com.onetrip.dto.CreateExpenseRequest;
import com.onetrip.dto.ExpenseResponse;
import com.onetrip.exception.AccessDeniedException;
import com.onetrip.exception.ExpenseNotFoundException;
import com.onetrip.exception.InvalidExpenseRequestException;
import com.onetrip.exception.PayerNotFoundException;
import com.onetrip.exception.TripNotFoundException;
import com.onetrip.model.Expense;
import com.onetrip.model.ExpenseSplit;
import com.onetrip.model.MembershipEntity;
import com.onetrip.model.MembershipStatus;
import com.onetrip.model.TripEntity;
import com.onetrip.repository.ExpenseRepository;
import com.onetrip.repository.ExpenseSplitRepository;
import com.onetrip.repository.MembershipRepository;
import com.onetrip.repository.TripRepository;
import com.onetrip.security.MembershipAuthorization;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Page;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

// US-008 / FR-007 / AC-012, AC-013 / SC-009, SC-010; US-009 / FR-008 (custom split)
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ExpenseServiceTest {

    private static final LocalDate DATE = LocalDate.parse("2026-08-02");

    private final UUID tripId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();

    @Mock
    private ExpenseRepository expenseRepository;
    @Mock
    private ExpenseSplitRepository splitRepository;
    @Mock
    private TripRepository tripRepository;
    @Mock
    private MembershipRepository membershipRepository;
    @Mock
    private MembershipAuthorization membershipAuthorization;

    private ExpenseService service;

    @BeforeEach
    void setUp() {
        service = new ExpenseService(expenseRepository, splitRepository, tripRepository,
                membershipRepository, membershipAuthorization);

        when(tripRepository.existsById(tripId)).thenReturn(true);
        when(tripRepository.findByIdForUpdate(tripId))
                .thenReturn(Optional.of(new TripEntity("Family Weekend", null, null, null)));
        when(expenseRepository.findByTripIdAndCreatedByAndIdempotencyKey(any(), any(), any()))
                .thenReturn(Optional.empty());
        when(expenseRepository.save(any(Expense.class))).thenAnswer(invocation -> {
            Expense expense = invocation.getArgument(0);
            expense.setId(UUID.randomUUID());
            return expense;
        });
        when(splitRepository.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    private MembershipEntity member(UUID id) {
        MembershipEntity member = new MembershipEntity();
        member.setId(id);
        member.setTripId(tripId);
        member.setUserId(UUID.randomUUID());
        member.setStatus(MembershipStatus.ACTIVE);
        return member;
    }

    private void activeMembers(UUID... ids) {
        List<MembershipEntity> members = java.util.Arrays.stream(ids).map(this::member).toList();
        when(membershipRepository.findByTripIdAndStatusOrderByJoinedAtAscIdAsc(tripId, MembershipStatus.ACTIVE))
                .thenReturn(members);
    }

    private CreateExpenseRequest request(long amountCents, UUID payer) {
        return new CreateExpenseRequest("  Shared dinner  ", amountCents, DATE, payer, " key-1 ");
    }

    private long total(ExpenseResponse response) {
        return response.splits().stream().mapToLong(ExpenseResponse.Split::shareCents).sum();
    }

    @Test
    @DisplayName("splits equally, gives the whole remainder to the payer, and shares sum to the amount")
    void create_EqualSplit_RemainderToPayer() {
        UUID payer = UUID.randomUUID();
        UUID other1 = UUID.randomUUID();
        UUID other2 = UUID.randomUUID();
        activeMembers(other1, payer, other2);

        ExpenseService.CreateResult result = service.create(tripId, userId, request(10_000L, payer));

        assertTrue(result.created());
        ExpenseResponse response = result.expense();
        assertEquals(3, response.splits().size());
        assertEquals(10_000L, total(response));
        for (ExpenseResponse.Split split : response.splits()) {
            long expected = split.memberId().equals(payer) ? 3_334L : 3_333L;
            assertEquals(expected, split.shareCents());
        }

        ArgumentCaptor<Expense> saved = ArgumentCaptor.forClass(Expense.class);
        verify(expenseRepository).save(saved.capture());
        assertEquals("Shared dinner", saved.getValue().getDescription());
        assertEquals("key-1", saved.getValue().getIdempotencyKey());
        assertEquals(userId, saved.getValue().getCreatedBy());
        assertEquals(tripId, saved.getValue().getTripId());
    }

    @Test
    @DisplayName("a trip with one member gives the payer the whole amount")
    void create_SingleMemberTrip() {
        UUID payer = UUID.randomUUID();
        activeMembers(payer);

        ExpenseResponse response = service.create(tripId, userId, request(4_599L, payer)).expense();

        assertEquals(1, response.splits().size());
        assertEquals(4_599L, response.splits().get(0).shareCents());
    }

    @Test
    @DisplayName("an amount smaller than the member count still sums exactly (others get zero)")
    void create_AmountSmallerThanMemberCount() {
        UUID payer = UUID.randomUUID();
        activeMembers(payer, UUID.randomUUID(), UUID.randomUUID());

        ExpenseResponse response = service.create(tripId, userId, request(2L, payer)).expense();

        assertEquals(2L, total(response));
        assertEquals(2L, response.splits().stream()
                .filter(split -> split.memberId().equals(payer)).findFirst().orElseThrow().shareCents());
    }

    @Test
    @DisplayName("a retry with the same idempotency key returns the original and writes nothing")
    void create_Retry_ReturnsOriginal() {
        UUID payer = UUID.randomUUID();
        Expense original = new Expense(tripId, "Dinner", 9_000L, DATE, payer, userId, "key-1");
        original.setId(UUID.randomUUID());
        when(expenseRepository.findByTripIdAndCreatedByAndIdempotencyKey(tripId, userId, "key-1"))
                .thenReturn(Optional.of(original));
        when(splitRepository.findByExpenseId(original.getId()))
                .thenReturn(List.of(new ExpenseSplit(original.getId(), payer, 9_000L)));

        ExpenseService.CreateResult result = service.create(tripId, userId, request(1L, payer));

        assertFalse(result.created());
        assertEquals(original.getId(), result.expense().id());
        assertEquals(9_000L, result.expense().amountCents());
        verify(expenseRepository, never()).save(any());
        verify(splitRepository, never()).saveAll(any());
    }

    @Test
    @DisplayName("an unknown trip is 404 and authorization is never reached")
    void create_UnknownTrip() {
        when(tripRepository.existsById(tripId)).thenReturn(false);

        assertThrows(TripNotFoundException.class,
                () -> service.create(tripId, userId, request(1_000L, UUID.randomUUID())));
        verifyNoInteractions(membershipAuthorization);
        verify(expenseRepository, never()).save(any());
    }

    @Test
    @DisplayName("a non-member is denied before the trip is locked or anything is written")
    void create_NonMember_Denied() {
        doThrow(new AccessDeniedException("not a member"))
                .when(membershipAuthorization).requireActiveMember(userId, tripId);

        assertThrows(AccessDeniedException.class,
                () -> service.create(tripId, userId, request(1_000L, UUID.randomUUID())));
        verify(tripRepository, never()).findByIdForUpdate(any());
        verify(expenseRepository, never()).save(any());
    }

    @Test
    @DisplayName("a payer who is not an active member of the trip is 404 and nothing is written")
    void create_PayerNotActiveMember() {
        activeMembers(UUID.randomUUID(), UUID.randomUUID());

        assertThrows(PayerNotFoundException.class,
                () -> service.create(tripId, userId, request(1_000L, UUID.randomUUID())));
        verify(expenseRepository, never()).save(any());
        verify(splitRepository, never()).saveAll(any());
    }

    @Test
    @DisplayName("lists paginated expenses chronologically with batch-loaded splits")
    void listReturnsPaginatedExpensesWithBatchLoadedSplits() {
        UUID payerId = UUID.randomUUID();
        UUID otherMemberId = UUID.randomUUID();
        Pageable pageable = PageRequest.of(0, 20);

        Expense expense = new Expense(
                tripId, "Dinner", 2500L, LocalDate.of(2026, 11, 10),
                payerId, userId, "idem-1");
        UUID expenseId = UUID.randomUUID();
        expense.setId(expenseId);

        when(tripRepository.existsById(tripId)).thenReturn(true);
        when(expenseRepository.findAllByTripIdOrderByExpenseDateAscCreatedAtAsc(tripId, pageable))
                .thenReturn(new PageImpl<>(List.of(expense), pageable, 1));
        when(splitRepository.findAllByExpenseIdIn(List.of(expenseId)))
                .thenReturn(List.of(
                        new ExpenseSplit(expenseId, payerId, 1250L),
                        new ExpenseSplit(expenseId, otherMemberId, 1250L)));

        Page<ExpenseResponse> result = service.list(tripId, userId, pageable);

        assertEquals(1, result.getTotalElements());
        assertEquals("Dinner", result.getContent().get(0).description());
        assertEquals(2, result.getContent().get(0).splits().size());
        verify(membershipAuthorization).requireActiveMember(userId, tripId);
        verify(splitRepository).findAllByExpenseIdIn(List.of(expenseId));
    }

    @Test
    @DisplayName("skips split query when the trip has no expenses")
    void listSkipsSplitQueryWhenTripHasNoExpenses() {
        Pageable pageable = PageRequest.of(0, 20);

        when(tripRepository.existsById(tripId)).thenReturn(true);
        when(expenseRepository.findAllByTripIdOrderByExpenseDateAscCreatedAtAsc(tripId, pageable))
                .thenReturn(Page.empty(pageable));

        Page<ExpenseResponse> result = service.list(tripId, userId, pageable);

        assertTrue(result.isEmpty());
        verify(splitRepository, never()).findAllByExpenseIdIn(any());
    }

    @Test
    @DisplayName("list throws 404 and skips authorization when the trip does not exist")
    void listThrowsTripNotFoundWhenTripMissing() {
        when(tripRepository.existsById(tripId)).thenReturn(false);

        assertThrows(TripNotFoundException.class,
                () -> service.list(tripId, userId, PageRequest.of(0, 20)));
        verifyNoInteractions(membershipAuthorization, expenseRepository, splitRepository);
    }

    private Expense savedExpense(UUID expenseId, UUID onTripId, UUID createdBy) {
        Expense expense = new Expense(onTripId, "Shared dinner", 10_000L, DATE, UUID.randomUUID(), createdBy, "key-del");
        expense.setId(expenseId);
        return expense;
    }

    @Test
    @DisplayName("delete removes the expense and its splits when the creator asks")
    void delete_Creator_RemovesExpenseAndSplits() {
        UUID expenseId = UUID.randomUUID();
        Expense expense = savedExpense(expenseId, tripId, userId);
        List<ExpenseSplit> splits = List.of(new ExpenseSplit(expenseId, UUID.randomUUID(), 5_000L),
                new ExpenseSplit(expenseId, UUID.randomUUID(), 5_000L));
        when(expenseRepository.findById(expenseId)).thenReturn(Optional.of(expense));
        when(splitRepository.findAllByExpenseId(expenseId)).thenReturn(splits);

        service.delete(tripId, expenseId, userId);

        verify(membershipAuthorization).requireActiveMember(userId, tripId);
        verify(splitRepository).deleteAll(splits);
        verify(expenseRepository).delete(expense);
    }

    @Test
    @DisplayName("delete is refused with 403 when someone else added the expense, and nothing is removed")
    void delete_NotCreator_Denied() {
        UUID expenseId = UUID.randomUUID();
        Expense expense = savedExpense(expenseId, tripId, UUID.randomUUID());
        when(expenseRepository.findById(expenseId)).thenReturn(Optional.of(expense));

        assertThrows(AccessDeniedException.class, () -> service.delete(tripId, expenseId, userId));

        verify(expenseRepository, never()).delete(any(Expense.class));
        verify(splitRepository, never()).deleteAll(any());
    }

    @Test
    @DisplayName("delete is refused for someone who is not an active member of the trip")
    void delete_NonMember_Denied() {
        UUID expenseId = UUID.randomUUID();
        doThrow(new AccessDeniedException("not a member"))
                .when(membershipAuthorization).requireActiveMember(userId, tripId);

        assertThrows(AccessDeniedException.class, () -> service.delete(tripId, expenseId, userId));

        verify(expenseRepository, never()).delete(any(Expense.class));
    }

    @Test
    @DisplayName("delete returns not found for an expense that belongs to a different trip")
    void delete_ExpenseOnAnotherTrip_NotFound() {
        UUID expenseId = UUID.randomUUID();
        Expense expense = savedExpense(expenseId, UUID.randomUUID(), userId);
        when(expenseRepository.findById(expenseId)).thenReturn(Optional.of(expense));

        assertThrows(ExpenseNotFoundException.class, () -> service.delete(tripId, expenseId, userId));

        verify(expenseRepository, never()).delete(any(Expense.class));
    }

    @Test
    @DisplayName("delete returns not found for an unknown expense and for an unknown trip")
    void delete_Unknown() {
        UUID expenseId = UUID.randomUUID();
        when(expenseRepository.findById(expenseId)).thenReturn(Optional.empty());
        assertThrows(ExpenseNotFoundException.class, () -> service.delete(tripId, expenseId, userId));

        UUID missingTrip = UUID.randomUUID();
        when(tripRepository.existsById(missingTrip)).thenReturn(false);
        assertThrows(TripNotFoundException.class, () -> service.delete(missingTrip, expenseId, userId));
    }

    // ---- US-009 / FR-008: custom dollar and excluded split allocations ----

    private CreateExpenseRequest.SplitShare share(UUID memberId, long cents) {
        return new CreateExpenseRequest.SplitShare(memberId, cents);
    }

    private CreateExpenseRequest customRequest(long amountCents, UUID payer, CreateExpenseRequest.SplitShare... shares) {
        return new CreateExpenseRequest("Shared dinner", amountCents, DATE, payer, "key-1",
                CreateExpenseRequest.SplitMode.CUSTOM, shares.length == 0 ? null : List.of(shares));
    }

    private long shareOf(ExpenseResponse response, UUID memberId) {
        return response.splits().stream().filter(split -> split.memberId().equals(memberId))
                .findFirst().orElseThrow().shareCents();
    }

    private InvalidExpenseRequestException rejected(CreateExpenseRequest request) {
        InvalidExpenseRequestException error = assertThrows(InvalidExpenseRequestException.class,
                () -> service.create(tripId, userId, request));
        verify(expenseRepository, never()).save(any());
        verify(splitRepository, never()).saveAll(any());
        return error;
    }

    @Test
    @DisplayName("custom split stores the exact cents for each listed member and they sum to the amount")
    void create_CustomSplit_ExactShares() {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        UUID c = UUID.randomUUID();
        activeMembers(a, b, c);

        ExpenseService.CreateResult result = service.create(tripId, userId,
                customRequest(10_000L, a, share(a, 5_000L), share(b, 3_001L), share(c, 1_999L)));

        assertTrue(result.created());
        assertEquals(3, result.expense().splits().size());
        assertEquals(5_000L, shareOf(result.expense(), a));
        assertEquals(3_001L, shareOf(result.expense(), b));
        assertEquals(1_999L, shareOf(result.expense(), c));
        assertEquals(10_000L, total(result.expense()));
    }

    @Test
    @DisplayName("a member left out of a custom split gets no split row")
    void create_CustomSplit_ExcludedMemberHasNoRow() {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        UUID c = UUID.randomUUID();
        activeMembers(a, b, c);

        ExpenseResponse response = service.create(tripId, userId,
                customRequest(10_000L, a, share(a, 6_000L), share(b, 4_000L))).expense();

        assertEquals(2, response.splits().size());
        assertTrue(response.splits().stream().noneMatch(split -> split.memberId().equals(c)));
        assertEquals(10_000L, total(response));
    }

    @Test
    @DisplayName("the payer can be excluded: paid the bill but owes nothing")
    void create_CustomSplit_PayerExcluded() {
        UUID payer = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        UUID c = UUID.randomUUID();
        activeMembers(payer, b, c);

        ExpenseResponse response = service.create(tripId, userId,
                customRequest(10_000L, payer, share(b, 7_000L), share(c, 3_000L))).expense();

        assertEquals(payer, response.payerMemberId());
        assertTrue(response.splits().stream().noneMatch(split -> split.memberId().equals(payer)));
        assertEquals(10_000L, total(response));
    }

    @Test
    @DisplayName("a custom split that does not add up is a plain-language 400 and nothing is written")
    void create_CustomSplit_SumMismatch() {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        activeMembers(a, b);

        InvalidExpenseRequestException error = rejected(
                customRequest(10_000L, a, share(a, 5_000L), share(b, 4_000L)));

        assertTrue(error.getMessage().contains("$90.00"));
        assertTrue(error.getMessage().contains("$100.00"));
        assertTrue(error.getMessage().contains("add up"));

        InvalidExpenseRequestException tooMuch = rejected(
                customRequest(10_000L, a, share(a, 5_000L), share(b, 5_001L)));
        assertTrue(tooMuch.getMessage().contains("$100.01"));
    }

    @Test
    @DisplayName("a zero custom amount is rejected: leave the member out instead")
    void create_CustomSplit_ZeroShare() {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        activeMembers(a, b);

        InvalidExpenseRequestException error = rejected(
                customRequest(10_000L, a, share(a, 10_000L), share(b, 0L)));

        assertTrue(error.getMessage().contains("greater than zero"));
    }

    @Test
    @DisplayName("a member listed twice is rejected")
    void create_CustomSplit_DuplicateMember() {
        UUID a = UUID.randomUUID();
        activeMembers(a, UUID.randomUUID());

        InvalidExpenseRequestException error = rejected(
                customRequest(10_000L, a, share(a, 4_000L), share(a, 6_000L)));

        assertTrue(error.getMessage().contains("only once"));
    }

    @Test
    @DisplayName("a member who is not an active member of this trip is rejected with 400")
    void create_CustomSplit_NotActiveMember() {
        UUID a = UUID.randomUUID();
        activeMembers(a, UUID.randomUUID());

        InvalidExpenseRequestException error = rejected(
                customRequest(10_000L, a, share(a, 5_000L), share(UUID.randomUUID(), 5_000L)));

        assertTrue(error.getMessage().contains("active member"));
    }

    @Test
    @DisplayName("CUSTOM without any splits is rejected")
    void create_CustomSplit_NoSplits() {
        UUID a = UUID.randomUUID();
        activeMembers(a, UUID.randomUUID());

        InvalidExpenseRequestException error = rejected(customRequest(10_000L, a));

        assertTrue(error.getMessage().contains("at least one member"));
    }

    @Test
    @DisplayName("a retry returns the original expense even if the retried custom payload is wrong")
    void create_CustomSplit_RetryReturnsOriginal() {
        UUID payer = UUID.randomUUID();
        Expense original = new Expense(tripId, "Dinner", 9_000L, DATE, payer, userId, "key-1");
        original.setId(UUID.randomUUID());
        when(expenseRepository.findByTripIdAndCreatedByAndIdempotencyKey(tripId, userId, "key-1"))
                .thenReturn(Optional.of(original));
        when(splitRepository.findByExpenseId(original.getId()))
                .thenReturn(List.of(new ExpenseSplit(original.getId(), payer, 9_000L)));

        ExpenseService.CreateResult result = service.create(tripId, userId,
                customRequest(1L, payer, share(payer, 5L)));

        assertFalse(result.created());
        assertEquals(original.getId(), result.expense().id());
        verify(expenseRepository, never()).save(any());
        verify(splitRepository, never()).saveAll(any());
    }

    @Test
    @DisplayName("an explicit EVEN request behaves exactly like the default")
    void create_ExplicitEven_SameAsDefault() {
        UUID payer = UUID.randomUUID();
        UUID other = UUID.randomUUID();
        activeMembers(payer, other);

        ExpenseResponse response = service.create(tripId, userId,
                new CreateExpenseRequest("Dinner", 1_001L, DATE, payer, "key-1",
                        CreateExpenseRequest.SplitMode.EVEN, null)).expense();

        assertEquals(501L, shareOf(response, payer));
        assertEquals(500L, shareOf(response, other));
    }
}
