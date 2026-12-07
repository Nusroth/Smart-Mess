package com.nusroth.smartmess.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.junit.Test;

public class MessDataTest {
    private static final LocalDate D7 = LocalDate.of(2026, 12, 7);
    private static final LocalDate D8 = LocalDate.of(2026, 12, 8);
    private static final YearMonth DEC = YearMonth.of(2026, 12);

    private static MessData sample() {
        MessData d = new MessData();
        d.setMembers(Arrays.asList(
                new Member("r", "Rahim", "", true, "uid-r"),
                new Member("k", "karim", "", true, null),
                new Member("s", "Sakib", "", false, null)));
        d.setMeals(Arrays.asList(
                new MealEntry("r", D7, 1, 1, 1),
                new MealEntry("k", D7, 0, 1, 1),
                new MealEntry("r", D8, 1, 0, 1),
                new MealEntry("s", LocalDate.of(2026, 11, 30), 1, 1, 1),
                new MealEntry("k", D8, 0, 0, 0)));   // empty entry is ignored
        d.setExpenses(Arrays.asList(
                new Expense("e1", Expense.Kind.BAZAR, D7, 50000, "rice", null),
                new Expense("e2", Expense.Kind.BILL, D8, 30000, "gas", "k"),
                new Expense("e0", Expense.Kind.BAZAR, LocalDate.of(2026, 11, 2), 999, "", null)));
        d.setDeposits(Arrays.asList(
                new Deposit("d1", "r", D7, 40000),
                new Deposit("d2", "s", LocalDate.of(2026, 11, 1), 1000)));
        return d;
    }

    @Test
    public void membersActiveFirstThenName() {
        List<Member> m = sample().members();
        assertEquals("karim", m.get(0).name);
        assertEquals("Rahim", m.get(1).name);
        assertEquals("Sakib", m.get(2).name);
        assertEquals(2, sample().activeMembers().size());
    }

    @Test
    public void findsMemberByAccount() {
        assertEquals("r", sample().memberForAccount("uid-r").id);
        assertNull(sample().memberForAccount("nobody"));
        assertNull(sample().memberForAccount(null));
    }

    @Test
    public void breakfastLunchDinnerCountsForADay() {
        int[] c = sample().dayCounts(D7);
        assertEquals(1, c[0]);
        assertEquals(2, c[1]);
        assertEquals(2, c[2]);
        assertEquals(5, c[3]);
        assertEquals(0, sample().dayCounts(LocalDate.of(2026, 12, 20))[3]);
    }

    @Test
    public void monthTotalsOnlyCountThatMonth() {
        Map<String, Double> t = sample().mealTotals(DEC);
        assertEquals(5.0, t.get("r"), 0);
        assertEquals(2.0, t.get("k"), 0);
        assertNull(t.get("s"));
    }

    @Test
    public void historySearchByNameAndDay() {
        MessData d = sample();
        assertEquals(3, d.history(DEC, "", null).size());
        List<MealEntry> all = d.history(DEC, null, null);
        assertEquals(D8, all.get(0).date);                 // newest day first
        assertEquals("k", all.get(1).memberId);            // same day sorted by name: karim, Rahim
        assertEquals(2, d.history(DEC, "RAH", null).size()); // any case
        assertEquals(1, d.history(DEC, "rah", D8).size());
        assertEquals(0, d.history(DEC, "zzz", null).size());
        assertEquals(1, d.history(YearMonth.of(2026, 11), "sak", null).size());
    }

    @Test
    public void copyPreviousDaySkipsFilledAndInactive() {
        MessData d = sample();
        List<MealEntry> copy = d.copyFromPreviousDay(D8);   // Rahim already has meals on the 8th
        assertEquals(1, copy.size());
        assertEquals("k", copy.get(0).memberId);
        assertEquals(D8, copy.get(0).date);
        assertEquals(2, copy.get(0).total());
        assertTrue(d.copyFromPreviousDay(LocalDate.of(2026, 12, 1)).isEmpty()); // Sakib left
    }

    @Test
    public void monthListsAndRecords() {
        MessData d = sample();
        assertEquals(2, d.expenses(DEC).size());
        assertEquals("e2", d.expenses(DEC).get(0).id);
        assertEquals(1, d.deposits(DEC).size());
        assertTrue(d.memberHasRecords("r"));
        assertTrue(d.memberHasRecords("k"));               // paid the gas bill
        d.setMeals(Arrays.asList());
        d.setDeposits(Arrays.asList());
        assertTrue(!d.memberHasRecords("s"));
    }

    @Test
    public void reportUsesBreakfastLunchDinnerTotals() {
        MonthReport r = sample().report(DEC);
        assertEquals(7.0, r.totalMeals, 0);
        assertEquals(50000.0 / 7, r.mealRate, 1e-9);
        assertEquals(30000, r.billTotal);
        assertEquals(r.fundBalance, r.lines.stream().mapToLong(l -> l.balance).sum());
    }

    @Test
    public void mealEntryKeyAndTotal() {
        assertEquals("r_2026-12-08", MealEntry.key("r", D8));
        assertEquals(3, new MealEntry("r", D8, 1, 1, 1).total());
    }
}
