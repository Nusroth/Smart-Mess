package com.nusroth.smartmess.core;

import java.util.Collections;
import java.util.List;

/** Everything the dashboard shows for one month. */
public final class MonthReport {

    /** One member's numbers for the month. balance > 0: the mess owes them; balance < 0: they owe the mess. */
    public static final class Line {
        public final Member member;
        public final double meals;
        public final long mealCost;
        public final long billShare;
        public final long deposited;
        public final long paidPersonally;
        public final long balance;

        Line(Member member, double meals, long mealCost, long billShare, long deposited, long paidPersonally) {
            this.member = member;
            this.meals = meals;
            this.mealCost = mealCost;
            this.billShare = billShare;
            this.deposited = deposited;
            this.paidPersonally = paidPersonally;
            this.balance = deposited + paidPersonally - mealCost - billShare;
        }

        public long totalCost() { return mealCost + billShare; }
        public long totalPaid() { return deposited + paidPersonally; }
    }

    /** "from pays to amount". A null id means the mess fund (cash with the manager). */
    public static final class Transfer {
        public final String fromId;
        public final String toId;
        public final long amount;

        Transfer(String fromId, String toId, long amount) {
            this.fromId = fromId;
            this.toId = toId;
            this.amount = amount;
        }
    }

    public final double totalMeals;
    public final long bazarTotal;
    public final long billTotal;
    public final long depositTotal;
    /** paisa per meal; 0 when nobody ate */
    public final double mealRate;
    public final long billPerMember;
    /** cash the manager should hold: deposits minus what the fund paid */
    public final long fundBalance;
    public final List<Line> lines;
    public final List<Transfer> transfers;

    MonthReport(double totalMeals, long bazarTotal, long billTotal, long depositTotal, double mealRate,
                long billPerMember, long fundBalance, List<Line> lines, List<Transfer> transfers) {
        this.totalMeals = totalMeals;
        this.bazarTotal = bazarTotal;
        this.billTotal = billTotal;
        this.depositTotal = depositTotal;
        this.mealRate = mealRate;
        this.billPerMember = billPerMember;
        this.fundBalance = fundBalance;
        this.lines = Collections.unmodifiableList(lines);
        this.transfers = Collections.unmodifiableList(transfers);
    }
}
