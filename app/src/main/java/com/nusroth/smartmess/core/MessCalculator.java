package com.nusroth.smartmess.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Works out a month's meal rate, each member's share and who should pay whom.
 *
 * Rules:
 *  - meal rate = bazar total / total meals
 *  - a member's meal cost = their meals x meal rate
 *  - bills are split equally between the members who took part that month
 *    (ate, deposited or paid something); if nobody has yet, between all active members
 *  - what a member paid = their deposits + expenses they paid from their own pocket
 *  - balance = paid - (meal cost + bill share)
 *
 * All rounding is done so that the shares add up to the exact totals, paisa for paisa.
 */
public final class MessCalculator {
    private MessCalculator() { }

    public static MonthReport calculate(List<Member> members, Map<String, Double> mealsByMember,
                                        List<Expense> expenses, List<Deposit> deposits) {
        Map<String, Long> deposited = new HashMap<>();
        long depositTotal = 0;
        for (Deposit d : deposits) {
            deposited.merge(d.memberId, d.amountPaisa, Long::sum);
            depositTotal += d.amountPaisa;
        }

        long bazar = 0, bills = 0, paidFromFund = 0;
        Map<String, Long> personal = new HashMap<>();
        for (Expense e : expenses) {
            if (e.kind == Expense.Kind.BAZAR) bazar += e.amountPaisa; else bills += e.amountPaisa;
            if (e.paidBy == null) paidFromFund += e.amountPaisa;
            else personal.merge(e.paidBy, e.amountPaisa, Long::sum);
        }

        // who is counted this month: everyone who took part, so old months don't change when people join or leave
        List<Member> counted = new ArrayList<>();
        for (Member m : members) {
            double meals = mealsByMember.getOrDefault(m.id, 0.0);
            if (meals > 0 || deposited.containsKey(m.id) || personal.containsKey(m.id)) counted.add(m);
        }
        if (counted.isEmpty()) {
            for (Member m : members) if (m.active) counted.add(m);
        }

        double totalMeals = 0;
        for (Member m : counted) totalMeals += mealsByMember.getOrDefault(m.id, 0.0);
        double rate = totalMeals > 0 ? bazar / totalMeals : 0;

        // meal costs: exact shares rounded with the largest-remainder method so they sum to the bazar total
        long[] mealCost = new long[counted.size()];
        if (totalMeals > 0) {
            double[] exact = new double[counted.size()];
            long assigned = 0;
            for (int i = 0; i < counted.size(); i++) {
                exact[i] = mealsByMember.getOrDefault(counted.get(i).id, 0.0) * rate;
                mealCost[i] = (long) Math.floor(exact[i]);
                assigned += mealCost[i];
            }
            distribute(mealCost, exact, bazar - assigned);
        }

        // bill shares: equal split, leftover paisa go one each to the first members
        long[] billShare = new long[counted.size()];
        long billPer = 0;
        if (!counted.isEmpty()) {
            billPer = bills / counted.size();
            long left = bills - billPer * counted.size();
            for (int i = 0; i < counted.size(); i++) billShare[i] = billPer + (i < left ? 1 : 0);
        }

        List<MonthReport.Line> lines = new ArrayList<>();
        for (int i = 0; i < counted.size(); i++) {
            Member m = counted.get(i);
            lines.add(new MonthReport.Line(m, mealsByMember.getOrDefault(m.id, 0.0), mealCost[i], billShare[i],
                    deposited.getOrDefault(m.id, 0L), personal.getOrDefault(m.id, 0L)));
        }

        long fundBalance = depositTotal - paidFromFund;
        List<MonthReport.Transfer> transfers = settle(lines, fundBalance);
        return new MonthReport(totalMeals, bazar, bills, depositTotal, rate, billPer, fundBalance, lines, transfers);
    }

    private static void distribute(long[] values, double[] exact, long remainder) {
        if (remainder <= 0) return;
        Integer[] order = new Integer[values.length];
        for (int i = 0; i < order.length; i++) order[i] = i;
        java.util.Arrays.sort(order, Comparator.comparingDouble((Integer i) -> -(exact[i] - Math.floor(exact[i]))).thenComparingInt(i -> i));
        for (int k = 0; k < remainder && order.length > 0; k++) values[order[k % order.length]]++;
    }

    /**
     * Pairs people who owe with people who are owed, biggest first, so the month closes
     * with as few payments as possible. The fund (manager's cash) takes part as one more person:
     * if it holds cash, it pays members back; if it is short, members pay into it.
     */
    static List<MonthReport.Transfer> settle(List<MonthReport.Line> lines, long fundBalance) {
        List<long[]> owe = new ArrayList<>();   // [index, amount]; index -1 = fund
        List<long[]> owed = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            long b = lines.get(i).balance;
            if (b < 0) owe.add(new long[]{i, -b});
            else if (b > 0) owed.add(new long[]{i, b});
        }
        if (fundBalance > 0) owe.add(new long[]{-1, fundBalance});
        else if (fundBalance < 0) owed.add(new long[]{-1, -fundBalance});

        owe.sort((a, b) -> Long.compare(b[1], a[1]));
        owed.sort((a, b) -> Long.compare(b[1], a[1]));

        List<MonthReport.Transfer> out = new ArrayList<>();
        int i = 0, j = 0;
        while (i < owe.size() && j < owed.size()) {
            long[] from = owe.get(i), to = owed.get(j);
            long amount = Math.min(from[1], to[1]);
            if (from[0] != to[0] && amount > 0) {
                out.add(new MonthReport.Transfer(idOf(lines, from[0]), idOf(lines, to[0]), amount));
            }
            from[1] -= amount;
            to[1] -= amount;
            if (from[1] == 0) i++;
            if (to[1] == 0) j++;
        }
        return out;
    }

    private static String idOf(List<MonthReport.Line> lines, long index) {
        return index < 0 ? null : lines.get((int) index).member.id;
    }
}
