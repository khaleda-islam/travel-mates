package com.onetrip.model;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Domain tests for Expense and ExpenseSplit.
 * Covers AC-012, AC-013 (FR-007), BR-004, BR-005, BR-006, SC-009, SC-010.
 */
class ExpenseSplitTest {

    private static final UUID TRIP = UUID.randomUUID();
    private static final UUID CREATOR = UUID.randomUUID();
    private static final LocalDate DATE = LocalDate.of(2026, 8, 2);

    private static Expense expense(long amountCents, UUID payer) {
        Expense e = new Expense(TRIP, "Shared dinner", amountCents, DATE, payer, CREATOR, "key-1");
        e.setId(UUID.randomUUID());
        return e;
    }

    private static List<UUID> members(int count) {
        List<UUID> ids = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            ids.add(UUID.randomUUID());
        }
        return ids;
    }

    private static long sum(List<ExpenseSplit> splits) {
        long total = 0;
        for (ExpenseSplit s : splits) {
            total += s.getShareCents();
        }
        return total;
    }

    private static long shareOf(List<ExpenseSplit> splits, UUID memberId) {
        return splits.stream()
                .filter(s -> s.getMemberId().equals(memberId))
                .findFirst()
                .orElseThrow()
                .getShareCents();
    }

    // AC-012 / SC-009: stored in integer cents with all fields kept

    @Test
    void constructor_StoresIntegerCentsAndFields() {
        UUID payer = UUID.randomUUID();
        Expense e = new Expense(TRIP, "Shared dinner", 18000L, DATE, payer, CREATOR, "key-1");

        assertEquals(18000L, e.getAmountCents());
        assertEquals(TRIP, e.getTripId());
        assertEquals("Shared dinner", e.getDescription());
        assertEquals(DATE, e.getExpenseDate());
        assertEquals(payer, e.getPayerMemberId());
        assertEquals(CREATOR, e.getCreatedBy());
        assertEquals("key-1", e.getIdempotencyKey());
    }

    @Test
    void moneyFields_AreLongNotFloatingPoint() throws NoSuchFieldException {
        Field amount = Expense.class.getDeclaredField("amountCents");
        Field share = ExpenseSplit.class.getDeclaredField("shareCents");

        assertEquals(long.class, amount.getType());
        assertEquals(long.class, share.getType());
    }

    // AC-013 / BR-004: equal split

    @Test
    void equalSplit_DividesEvenly() {
        List<UUID> ids = members(3);
        Expense e = expense(18000L, ids.get(0));

        List<ExpenseSplit> splits = e.buildEqualSplits(ids);

        assertEquals(3, splits.size());
        for (ExpenseSplit s : splits) {
            assertEquals(6000L, s.getShareCents());
            assertEquals(e.getId(), s.getExpenseId());
        }
        assertEquals(18000L, sum(splits));
    }

    // AC-013 / BR-006 / SC-010: remainder goes to the payer

    @Test
    void equalSplit_GivesRemainderToPayer() {
        List<UUID> ids = members(3);
        UUID payer = ids.get(1);
        Expense e = expense(10000L, payer);

        List<ExpenseSplit> splits = e.buildEqualSplits(ids);

        assertEquals(3334L, shareOf(splits, payer));
        assertEquals(3333L, shareOf(splits, ids.get(0)));
        assertEquals(3333L, shareOf(splits, ids.get(2)));
        assertEquals(10000L, sum(splits));
    }

    @Test
    void equalSplit_PayerReceivesWholeRemainderNotOneCentEach() {
        List<UUID> ids = members(4);
        UUID payer = ids.get(3);
        Expense e = expense(10L, payer); // 10 / 4 = 2 remainder 2

        List<ExpenseSplit> splits = e.buildEqualSplits(ids);

        assertEquals(4L, shareOf(splits, payer));
        assertEquals(2L, shareOf(splits, ids.get(0)));
        assertEquals(2L, shareOf(splits, ids.get(1)));
        assertEquals(2L, shareOf(splits, ids.get(2)));
        assertEquals(10L, sum(splits));
    }

    @Test
    void equalSplit_AmountSmallerThanMemberCountGivesZeroSharesAndPayerKeepsAll() {
        List<UUID> ids = members(3);
        UUID payer = ids.get(2);
        Expense e = expense(1L, payer);

        List<ExpenseSplit> splits = e.buildEqualSplits(ids);

        assertEquals(1L, shareOf(splits, payer));
        assertEquals(0L, shareOf(splits, ids.get(0)));
        assertEquals(0L, shareOf(splits, ids.get(1)));
        assertEquals(1L, sum(splits));
    }

    @Test
    void equalSplit_SingleMemberGetsEverything() {
        List<UUID> ids = members(1);
        Expense e = expense(999L, ids.get(0));

        List<ExpenseSplit> splits = e.buildEqualSplits(ids);

        assertEquals(1, splits.size());
        assertEquals(999L, splits.get(0).getShareCents());
    }

    @Test
    void equalSplit_IsDeterministicAndKeepsInputOrder() {
        List<UUID> ids = members(5);
        Expense e = expense(12345L, ids.get(2));

        List<ExpenseSplit> first = e.buildEqualSplits(ids);
        List<ExpenseSplit> second = e.buildEqualSplits(ids);

        for (int i = 0; i < ids.size(); i++) {
            assertEquals(ids.get(i), first.get(i).getMemberId());
            assertEquals(first.get(i).getShareCents(), second.get(i).getShareCents());
        }
    }

    @Test
    void equalSplit_HandlesLargeAmountsWithoutOverflow() {
        List<UUID> ids = members(3);
        Expense e = expense(Long.MAX_VALUE, ids.get(0));

        List<ExpenseSplit> splits = e.buildEqualSplits(ids);

        assertEquals(Long.MAX_VALUE, sum(splits));
        e.validateSplits(splits);
    }

    // Property style: for every amount and member count, shares total exactly (zero-sum basis)

    @Test
    void equalSplit_SharesAlwaysSumExactlyAndNonPayersAreEqual() {
        for (int count = 1; count <= 12; count++) {
            for (long amount = 1; amount <= 500; amount++) {
                List<UUID> ids = members(count);
                UUID payer = ids.get(count - 1);
                Expense e = expense(amount, payer);

                List<ExpenseSplit> splits = e.buildEqualSplits(ids);

                assertEquals(amount, sum(splits), "amount=" + amount + " members=" + count);
                long base = amount / count;
                for (ExpenseSplit s : splits) {
                    assertTrue(s.getShareCents() >= 0);
                    if (!s.getMemberId().equals(payer)) {
                        assertEquals(base, s.getShareCents());
                    }
                }
                assertEquals(base + amount % count, shareOf(splits, payer));
            }
        }
    }

    // Split building preconditions

    @Test
    void equalSplit_PayerNotAmongMembers_IsRejected() {
        Expense e = expense(1000L, UUID.randomUUID());

        assertThrows(IllegalArgumentException.class, () -> e.buildEqualSplits(members(3)));
    }

    @Test
    void equalSplit_EmptyOrNullMembers_IsRejected() {
        Expense e = expense(1000L, UUID.randomUUID());

        assertThrows(IllegalArgumentException.class, () -> e.buildEqualSplits(List.of()));
        assertThrows(IllegalArgumentException.class, () -> e.buildEqualSplits(null));
    }

    @Test
    void equalSplit_DuplicateMembers_IsRejected() {
        UUID payer = UUID.randomUUID();
        Expense e = expense(1000L, payer);

        assertThrows(IllegalArgumentException.class, () -> e.buildEqualSplits(List.of(payer, payer)));
    }

    @Test
    void equalSplit_NullMemberInList_IsRejected() {
        UUID payer = UUID.randomUUID();
        Expense e = expense(1000L, payer);
        List<UUID> withNull = new ArrayList<>();
        withNull.add(payer);
        withNull.add(null);

        assertThrows(IllegalArgumentException.class, () -> e.buildEqualSplits(withNull));
    }

    @Test
    void equalSplit_ExpenseWithoutId_IsRejected() {
        UUID payer = UUID.randomUUID();
        Expense unsaved = new Expense(TRIP, "Taxi", 500L, DATE, payer, CREATOR, "key-2");

        assertThrows(IllegalStateException.class, () -> unsaved.buildEqualSplits(List.of(payer)));
    }

    // Expense validation: invalid amounts and fields never create an entity

    @Test
    void constructor_ZeroOrNegativeAmount_IsRejected() {
        UUID payer = UUID.randomUUID();

        assertThrows(IllegalArgumentException.class,
                () -> new Expense(TRIP, "Taxi", 0L, DATE, payer, CREATOR, "k"));
        assertThrows(IllegalArgumentException.class,
                () -> new Expense(TRIP, "Taxi", -1L, DATE, payer, CREATOR, "k"));
    }

    @Test
    void constructor_MissingRequiredFields_AreRejected() {
        UUID payer = UUID.randomUUID();

        assertThrows(IllegalArgumentException.class,
                () -> new Expense(null, "Taxi", 100L, DATE, payer, CREATOR, "k"));
        assertThrows(IllegalArgumentException.class,
                () -> new Expense(TRIP, "  ", 100L, DATE, payer, CREATOR, "k"));
        assertThrows(IllegalArgumentException.class,
                () -> new Expense(TRIP, null, 100L, DATE, payer, CREATOR, "k"));
        assertThrows(IllegalArgumentException.class,
                () -> new Expense(TRIP, "Taxi", 100L, null, payer, CREATOR, "k"));
        assertThrows(IllegalArgumentException.class,
                () -> new Expense(TRIP, "Taxi", 100L, DATE, null, CREATOR, "k"));
        assertThrows(IllegalArgumentException.class,
                () -> new Expense(TRIP, "Taxi", 100L, DATE, payer, null, "k"));
        assertThrows(IllegalArgumentException.class,
                () -> new Expense(TRIP, "Taxi", 100L, DATE, payer, CREATOR, " "));
        assertThrows(IllegalArgumentException.class,
                () -> new Expense(TRIP, "Taxi", 100L, DATE, payer, CREATOR, null));
    }

    // ExpenseSplit validation

    @Test
    void split_NegativeShare_IsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> new ExpenseSplit(UUID.randomUUID(), UUID.randomUUID(), -1L));
    }

    @Test
    void split_ZeroShare_IsAllowed() {
        ExpenseSplit s = new ExpenseSplit(UUID.randomUUID(), UUID.randomUUID(), 0L);

        assertEquals(0L, s.getShareCents());
    }

    @Test
    void split_MissingIds_AreRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> new ExpenseSplit(null, UUID.randomUUID(), 1L));
        assertThrows(IllegalArgumentException.class,
                () -> new ExpenseSplit(UUID.randomUUID(), null, 1L));
    }

    // Aggregate invariant: sum(shareCents) == amountCents, at least one split

    @Test
    void validateSplits_MatchingTotal_Passes() {
        List<UUID> ids = members(3);
        Expense e = expense(10000L, ids.get(0));

        e.validateSplits(e.buildEqualSplits(ids));
    }

    @Test
    void validateSplits_TotalMismatch_IsRejected() {
        List<UUID> ids = members(2);
        Expense e = expense(1000L, ids.get(0));
        List<ExpenseSplit> wrong = List.of(
                new ExpenseSplit(e.getId(), ids.get(0), 400L),
                new ExpenseSplit(e.getId(), ids.get(1), 400L));

        assertThrows(IllegalArgumentException.class, () -> e.validateSplits(wrong));
    }

    @Test
    void validateSplits_EmptyOrNull_IsRejected() {
        Expense e = expense(1000L, UUID.randomUUID());

        assertThrows(IllegalArgumentException.class, () -> e.validateSplits(List.of()));
        assertThrows(IllegalArgumentException.class, () -> e.validateSplits(null));
    }
}
