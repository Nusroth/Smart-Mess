package com.nusroth.smartmess.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

public class MessCalculatorTest {
    private static final LocalDate D = LocalDate.of(2026, 12, 1);

    private static Member m(long id, String name) { return new Member(String.valueOf(id), name, "", true, null); }

    private static Map<String, Double> meals(double... pairs) {
        Map<String, Double> map = new HashMap<>();
        for (int i = 0; i < pairs.length; i += 2) map.put(String.valueOf((long) pairs[i]), pairs[i + 1]);
        return map;
    }

    private static long sumBalances(MonthReport r) {
        long s = 0;
        for (MonthReport.Line l : r.lines) s += l.balance;
        return s;
    }

    @Test
    public void mealRateAndShares() {
        List<Member> members = Arrays.asList(m(1, "A"), m(2, "B"), m(3, "C"));
        List<Expense> ex = Arrays.asList(
                new Expense("1", Expense.Kind.BAZAR, D, 300000, "rice", null),
                new Expense("2", Expense.Kind.BILL, D, 90000, "gas", null));
        List<Deposit> dep = Arrays.asList(
                new Deposit("1", "1", D, 200000), new Deposit("2", "2", D, 100000), new Deposit("3", "3", D, 100000));
        MonthReport r = MessCalculator.calculate(members, meals(1, 30, 2, 20, 3, 10), ex, dep);

        assertEquals(60.0, r.totalMeals, 0);
        assertEquals(5000.0, r.mealRate, 1e-9);          // 3000 taka / 60 meals = 50 taka
        assertEquals(30000, r.billPerMember);
        assertEquals(150000, r.lines.get(0).mealCost);
        assertEquals(100000, r.lines.get(1).mealCost);
        assertEquals(50000, r.lines.get(2).mealCost);
        assertEquals(200000 - 150000 - 30000, r.lines.get(0).balance);
        assertEquals(10000, r.fundBalance);
        assertEquals(r.fundBalance, sumBalances(r));
    }

    @Test
    public void roundingAddsUpExactly() {
        List<Member> members = Arrays.asList(m(1, "A"), m(2, "B"), m(3, "C"));
        List<Expense> ex = Arrays.asList(
                new Expense("1", Expense.Kind.BAZAR, D, 100000, "", null),
                new Expense("2", Expense.Kind.BILL, D, 100, "", null));
        MonthReport r = MessCalculator.calculate(members, meals(1, 1, 2, 1, 3, 1), ex, Collections.emptyList());
        long meal = 0, bill = 0;
        for (MonthReport.Line l : r.lines) { meal += l.mealCost; bill += l.billShare; }
        assertEquals(100000, meal);
        assertEquals(100, bill);
        assertEquals(-100100, r.fundBalance);
        assertEquals(r.fundBalance, sumBalances(r));
    }

    @Test
    public void halfMeals() {
        List<Member> members = Arrays.asList(m(1, "A"), m(2, "B"));
        List<Expense> ex = Collections.singletonList(new Expense("1", Expense.Kind.BAZAR, D, 40000, "", null));
        MonthReport r = MessCalculator.calculate(members, meals(1, 1.5, 2, 2.5), ex, Collections.emptyList());
        assertEquals(4.0, r.totalMeals, 0);
        assertEquals(15000, r.lines.get(0).mealCost);
        assertEquals(25000, r.lines.get(1).mealCost);
    }

    @Test
    public void personalPaymentCountsAsPaid() {
        List<Member> members = Arrays.asList(m(1, "A"), m(2, "B"));
        List<Expense> ex = Collections.singletonList(new Expense("1", Expense.Kind.BAZAR, D, 100000, "", "1"));
        MonthReport r = MessCalculator.calculate(members, meals(1, 5, 2, 5), ex, Collections.emptyList());
        assertEquals(50000, r.lines.get(0).balance);
        assertEquals(-50000, r.lines.get(1).balance);
        assertEquals(0, r.fundBalance);
        assertEquals(1, r.transfers.size());
        MonthReport.Transfer t = r.transfers.get(0);
        assertEquals("2", t.fromId);
        assertEquals("1", t.toId);
        assertEquals(50000, t.amount);
    }

    @Test
    public void fundPaysBackLeftoverCash() {
        List<Member> members = Arrays.asList(m(1, "A"), m(2, "B"));
        List<Expense> ex = Collections.singletonList(new Expense("1", Expense.Kind.BAZAR, D, 60000, "", null));
        List<Deposit> dep = Arrays.asList(new Deposit("1", "1", D, 50000), new Deposit("2", "2", D, 50000));
        MonthReport r = MessCalculator.calculate(members, meals(1, 3, 2, 3), ex, dep);
        assertEquals(40000, r.fundBalance);
        assertEquals(2, r.transfers.size());
        for (MonthReport.Transfer t : r.transfers) {
            assertNull(t.fromId);
            assertEquals(20000, t.amount);
        }
    }

    @Test
    public void settlementClearsEveryBalance() {
        List<Member> members = new ArrayList<>();
        for (long i = 1; i <= 6; i++) members.add(m(i, "M" + i));
        List<Expense> ex = Arrays.asList(
                new Expense("1", Expense.Kind.BAZAR, D, 812345, "", null),
                new Expense("2", Expense.Kind.BAZAR, D, 123456, "", "3"),
                new Expense("3", Expense.Kind.BILL, D, 250001, "", "5"),
                new Expense("4", Expense.Kind.BILL, D, 70000, "", null));
        List<Deposit> dep = Arrays.asList(new Deposit("1", "1", D, 300000), new Deposit("2", "2", D, 150000),
                new Deposit("3", "4", D, 420000), new Deposit("4", "6", D, 5000));
        MonthReport r = MessCalculator.calculate(members, meals(1, 40, 2, 31.5, 3, 12, 4, 60, 5, 0.5, 6, 22), ex, dep);
        assertEquals(r.fundBalance, sumBalances(r));

        Map<String, Long> bal = new HashMap<>();
        for (MonthReport.Line l : r.lines) bal.put(l.member.id, l.balance);
        long fund = -r.fundBalance;
        for (MonthReport.Transfer t : r.transfers) {
            assertTrue(t.amount > 0);
            if (t.fromId == null) fund += t.amount; else bal.merge(t.fromId, t.amount, Long::sum);
            if (t.toId == null) fund -= t.amount; else bal.merge(t.toId, -t.amount, Long::sum);
        }
        for (long b : bal.values()) assertEquals(0, b);
        assertEquals(0, fund);
        assertTrue(r.transfers.size() <= 6);
    }

    @Test
    public void inactiveMemberWithNoActivityIsSkipped() {
        List<Member> members = Arrays.asList(m(1, "A"), new Member("2", "Gone", "", false, null));
        List<Expense> ex = Collections.singletonList(new Expense("1", Expense.Kind.BILL, D, 10000, "", null));
        MonthReport r = MessCalculator.calculate(members, meals(1, 2), ex, Collections.emptyList());
        assertEquals(1, r.lines.size());
        assertEquals(10000, r.lines.get(0).billShare);
    }

    @Test
    public void emptyMonth() {
        MonthReport r = MessCalculator.calculate(Collections.emptyList(), new HashMap<>(),
                Collections.emptyList(), Collections.emptyList());
        assertEquals(0, r.lines.size());
        assertEquals(0, r.transfers.size());
        assertEquals(0.0, r.mealRate, 0);
    }

    @Test
    public void moneyParseAndFormat() {
        assertEquals(125050, Money.parse("1,250.5"));
        assertEquals(100, Money.parse("1"));
        assertEquals(-1, Money.parse("0"));
        assertEquals(-1, Money.parse("-5"));
        assertEquals(-1, Money.parse("1.234"));
        assertEquals(-1, Money.parse("abc"));
        assertEquals("৳1,250.50", Money.format(125050));
        assertEquals("৳1,250", Money.format(125000));
        assertEquals("-৳20", Money.format(-2000));
        assertEquals("1250.5", Money.toInput(125050));
        assertEquals("1.5", Money.meals(1.5));
        assertEquals("2", Money.meals(2.0));
    }
}
