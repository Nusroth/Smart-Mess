package com.nusroth.smartmess.core;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Everything the app knows about one mess, held in memory.
 * The online store fills it; the screens only read from it. Plain Java, so it is unit tested.
 */
public final class MessData {
    private final List<Member> members = new ArrayList<>();
    private final List<MealEntry> meals = new ArrayList<>();
    private final List<Expense> expenses = new ArrayList<>();
    private final List<Deposit> deposits = new ArrayList<>();

    private static final Comparator<Member> BY_STATUS_THEN_NAME = Comparator
            .comparing((Member m) -> !m.active)
            .thenComparing(m -> m.name.toLowerCase(Locale.ROOT));

    public void setMembers(Collection<Member> list) {
        members.clear();
        members.addAll(list);
        members.sort(BY_STATUS_THEN_NAME);
    }

    public void setMeals(Collection<MealEntry> list) {
        meals.clear();
        for (MealEntry e : list) if (!e.isEmpty()) meals.add(e);
    }

    public void setExpenses(Collection<Expense> list) {
        expenses.clear();
        expenses.addAll(list);
    }

    public void setDeposits(Collection<Deposit> list) {
        deposits.clear();
        deposits.addAll(list);
    }

    // ---------- members ----------

    /** Active members first, then by name. */
    public List<Member> members() { return new ArrayList<>(members); }

    public List<Member> activeMembers() {
        List<Member> out = new ArrayList<>();
        for (Member m : members) if (m.active) out.add(m);
        return out;
    }

    public Member member(String id) {
        for (Member m : members) if (m.id.equals(id)) return m;
        return null;
    }

    public Member memberForAccount(String uid) {
        if (uid == null) return null;
        for (Member m : members) if (uid.equals(m.uid)) return m;
        return null;
    }

    public Map<String, String> names() {
        Map<String, String> out = new HashMap<>();
        for (Member m : members) out.put(m.id, m.name);
        return out;
    }

    /** True when deleting the member would change saved months. */
    public boolean memberHasRecords(String id) {
        for (MealEntry e : meals) if (e.memberId.equals(id)) return true;
        for (Deposit d : deposits) if (d.memberId.equals(id)) return true;
        for (Expense e : expenses) if (id.equals(e.paidBy)) return true;
        return false;
    }

    // ---------- meals ----------

    public Map<String, MealEntry> mealsOn(LocalDate day) {
        Map<String, MealEntry> out = new HashMap<>();
        for (MealEntry e : meals) if (e.date.equals(day)) out.put(e.memberId, e);
        return out;
    }

    /** Breakfast, lunch, dinner and total meals on one day. */
    public int[] dayCounts(LocalDate day) {
        int[] c = new int[4];
        for (MealEntry e : meals) {
            if (!e.date.equals(day)) continue;
            c[0] += e.breakfast;
            c[1] += e.lunch;
            c[2] += e.dinner;
            c[3] += e.total();
        }
        return c;
    }

    public Map<String, Double> mealTotals(YearMonth month) {
        Map<String, Double> out = new HashMap<>();
        for (MealEntry e : meals) {
            if (YearMonth.from(e.date).equals(month)) out.merge(e.memberId, (double) e.total(), Double::sum);
        }
        return out;
    }

    /** The day before's meals for members who have nothing entered on this day yet. */
    public List<MealEntry> copyFromPreviousDay(LocalDate day) {
        Map<String, MealEntry> today = mealsOn(day);
        List<MealEntry> out = new ArrayList<>();
        for (MealEntry e : mealsOn(day.minusDays(1)).values()) {
            Member m = member(e.memberId);
            if (m != null && m.active && !today.containsKey(e.memberId)) {
                out.add(new MealEntry(e.memberId, day, e.breakfast, e.lunch, e.dinner));
            }
        }
        return out;
    }

    /**
     * Meal history for a month, newest day first.
     * nameQuery keeps members whose name contains it (any case); day, if given, keeps only that day.
     */
    public List<MealEntry> history(YearMonth month, String nameQuery, LocalDate day) {
        String q = nameQuery == null ? "" : nameQuery.trim().toLowerCase(Locale.ROOT);
        Map<String, String> names = names();
        List<MealEntry> out = new ArrayList<>();
        for (MealEntry e : meals) {
            if (!YearMonth.from(e.date).equals(month)) continue;
            if (day != null && !e.date.equals(day)) continue;
            String name = names.getOrDefault(e.memberId, "");
            if (!q.isEmpty() && !name.toLowerCase(Locale.ROOT).contains(q)) continue;
            out.add(e);
        }
        out.sort(Comparator.comparing((MealEntry e) -> e.date).reversed()
                .thenComparing(e -> names.getOrDefault(e.memberId, "").toLowerCase(Locale.ROOT)));
        return out;
    }

    // ---------- money ----------

    public List<Expense> expenses(YearMonth month) {
        List<Expense> out = new ArrayList<>();
        for (Expense e : expenses) if (YearMonth.from(e.date).equals(month)) out.add(e);
        out.sort(Comparator.comparing((Expense e) -> e.date).reversed().thenComparing(e -> e.id));
        return out;
    }

    public List<Deposit> deposits(YearMonth month) {
        List<Deposit> out = new ArrayList<>();
        for (Deposit d : deposits) if (YearMonth.from(d.date).equals(month)) out.add(d);
        out.sort(Comparator.comparing((Deposit d) -> d.date).reversed().thenComparing(d -> d.id));
        return out;
    }

    public MonthReport report(YearMonth month) {
        return MessCalculator.calculate(members(), mealTotals(month), expenses(month), deposits(month));
    }
}
