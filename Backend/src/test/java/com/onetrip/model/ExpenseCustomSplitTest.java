package com.onetrip.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeSet;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// US-009 / FR-008: custom dollar and excluded split allocations (domain rules, no Spring)
class ExpenseCustomSplitTest {

    private static final LocalDate DATE = LocalDate.parse("2026-08-02");

    private Expense expense(long amountCents, UUID payer) {
        Expense expense = new Expense(UUID.randomUUID(), "Dinner", amountCents, DATE, payer,
                UUID.randomUUID(), "key-1");
        expense.setId(UUID.randomUUID());
        return expense;
    }

    private Map<UUID, Long> shares(Object... memberAndCents) {
        Map<UUID, Long> map = new LinkedHashMap<>();
        for (int i = 0; i < memberAndCents.length; i += 2) {
            map.put((UUID) memberAndCents[i], (Long) memberAndCents[i + 1]);
        }
        return map;
    }

    private String messageOf(Expense expense, List<UUID> active, Map<UUID, Long> shares) {
        return assertThrows(IllegalArgumentException.class,
                () -> expense.validateCustomShares(active, shares)).getMessage();
    }

    @Test
    @DisplayName("builds one row per listed member in the given order with the exact cents")
    void buildsExactRowsInOrder() {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        UUID c = UUID.randomUUID();
        Expense expense = expense(10_000L, a);

        List<ExpenseSplit> splits = expense.buildCustomSplits(List.of(a, b, c), shares(b, 7_000L, a, 3_000L));

        assertEquals(2, splits.size());
        assertEquals(b, splits.get(0).getMemberId());
        assertEquals(7_000L, splits.get(0).getShareCents());
        assertEquals(a, splits.get(1).getMemberId());
        assertEquals(3_000L, splits.get(1).getShareCents());
        assertEquals(expense.getId(), splits.get(0).getExpenseId());
        expense.validateSplits(splits);
    }

    @Test
    @DisplayName("the payer may be left out and a single listed member may owe everything")
    void payerExcludedAndSingleParticipant() {
        UUID payer = UUID.randomUUID();
        UUID other = UUID.randomUUID();
        Expense expense = expense(4_599L, payer);

        List<ExpenseSplit> splits = expense.buildCustomSplits(List.of(payer, other), shares(other, 4_599L));

        assertEquals(1, splits.size());
        assertEquals(other, splits.get(0).getMemberId());
    }

    @Test
    @DisplayName("building splits before the expense is saved is a programming error")
    void requiresSavedExpense() {
        UUID a = UUID.randomUUID();
        Expense unsaved = new Expense(UUID.randomUUID(), "Dinner", 500L, DATE, a, UUID.randomUUID(), "k");

        assertThrows(IllegalStateException.class,
                () -> unsaved.buildCustomSplits(List.of(a), shares(a, 500L)));
    }

    @Test
    @DisplayName("a mismatch names both totals in dollars and cents")
    void mismatchMessageShowsDollars() {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();

        String message = messageOf(expense(1_205L, a), List.of(a, b), shares(a, 1_000L));

        assertTrue(message.contains("$10.00"), message);
        assertTrue(message.contains("$12.05"), message);
    }

    @Test
    @DisplayName("zero and negative shares, unknown members and empty input are rejected")
    void rejectsInvalidInput() {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        List<UUID> active = List.of(a, b);
        Expense expense = expense(1_000L, a);

        assertTrue(messageOf(expense, active, shares(a, 1_000L, b, 0L)).contains("greater than zero"));
        assertTrue(messageOf(expense, active, shares(a, 1_500L, b, -500L)).contains("greater than zero"));
        assertTrue(messageOf(expense, active, shares(a, 500L, UUID.randomUUID(), 500L)).contains("active member"));
        assertTrue(messageOf(expense, active, new LinkedHashMap<>()).contains("at least one member"));
        assertTrue(messageOf(expense, active, null).contains("at least one member"));
        assertThrows(IllegalArgumentException.class,
                () -> expense.validateCustomShares(List.of(), shares(a, 1_000L)));
    }

    @Test
    @DisplayName("shares that overflow a long are rejected, not wrapped around")
    void overflowIsRejected() {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();

        String message = messageOf(expense(1_000L, a), List.of(a, b), shares(a, Long.MAX_VALUE, b, 1L));

        assertTrue(message.contains("too large"), message);
    }

    @Test
    @DisplayName("property: any positive partition among any active subset sums to the amount and balances to zero")
    void propertyValidPartitionsSumAndBalanceToZero() {
        Random random = new Random(20261130L);
        for (int run = 0; run < 2_000; run++) {
            int memberCount = 1 + random.nextInt(12);
            List<UUID> active = new ArrayList<>();
            for (int i = 0; i < memberCount; i++) {
                active.add(UUID.randomUUID());
            }
            UUID payer = active.get(random.nextInt(memberCount));
            long amount = 1 + Math.floorMod(random.nextLong(), 5_000_000L);

            int participants = 1 + random.nextInt((int) Math.min(memberCount, amount));
            List<UUID> chosen = new ArrayList<>(active);
            java.util.Collections.shuffle(chosen, random);
            chosen = chosen.subList(0, participants);
            long[] parts = partition(random, amount, participants);

            Map<UUID, Long> shares = new LinkedHashMap<>();
            for (int i = 0; i < participants; i++) {
                shares.put(chosen.get(i), parts[i]);
            }

            Expense expense = expense(amount, payer);
            List<ExpenseSplit> splits = expense.buildCustomSplits(active, shares);

            long owed = splits.stream().mapToLong(ExpenseSplit::getShareCents).sum();
            assertEquals(amount, owed, "shares must sum to the amount");

            // Net balance = paid - owed for every member; the ledger must be zero-sum.
            Map<UUID, Long> net = new HashMap<>();
            active.forEach(id -> net.put(id, 0L));
            net.merge(payer, amount, Long::sum);
            for (ExpenseSplit split : splits) {
                net.merge(split.getMemberId(), -split.getShareCents(), Long::sum);
            }
            assertEquals(0L, net.values().stream().mapToLong(Long::longValue).sum());
        }
    }

    @Test
    @DisplayName("property: moving even one cent off the total is always blocked")
    void propertyOffByOneIsBlocked() {
        Random random = new Random(42L);
        for (int run = 0; run < 1_000; run++) {
            int participants = 1 + random.nextInt(8);
            long amount = participants + Math.floorMod(random.nextLong(), 1_000_000L);
            List<UUID> active = new ArrayList<>();
            for (int i = 0; i < participants; i++) {
                active.add(UUID.randomUUID());
            }
            long[] parts = partition(random, amount, participants);
            int victim = random.nextInt(participants);
            long delta = random.nextBoolean() ? 1 : -1;
            // Keep the entry positive so only the sum rule can be what fails.
            if (parts[victim] + delta <= 0) {
                delta = 1;
            }
            parts[victim] += delta;

            Map<UUID, Long> shares = new LinkedHashMap<>();
            for (int i = 0; i < participants; i++) {
                shares.put(active.get(i), parts[i]);
            }

            String message = messageOf(expense(amount, active.get(0)), active, shares);
            assertTrue(message.contains("add up"), message);
        }
    }

    /** Splits {@code amount} into {@code parts} positive integers that sum to it exactly. */
    private static long[] partition(Random random, long amount, int parts) {
        long[] result = new long[parts];
        if (parts == 1) {
            result[0] = amount;
            return result;
        }
        TreeSet<Long> cuts = new TreeSet<>();
        while (cuts.size() < parts - 1) {
            cuts.add(1 + Math.floorMod(random.nextLong(), amount - 1));
        }
        long previous = 0;
        int index = 0;
        for (long cut : cuts) {
            result[index++] = cut - previous;
            previous = cut;
        }
        result[index] = amount - previous;
        return result;
    }
}
