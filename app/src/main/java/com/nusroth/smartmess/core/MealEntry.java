package com.nusroth.smartmess.core;

import java.time.LocalDate;

/** One member's meals on one day: breakfast, lunch and dinner, each 0 or more (more than 1 = guests). */
public final class MealEntry {
    public final String memberId;
    public final LocalDate date;
    public final int breakfast;
    public final int lunch;
    public final int dinner;

    public MealEntry(String memberId, LocalDate date, int breakfast, int lunch, int dinner) {
        if (breakfast < 0 || lunch < 0 || dinner < 0) throw new IllegalArgumentException("meal counts can't be negative");
        this.memberId = memberId;
        this.date = date;
        this.breakfast = breakfast;
        this.lunch = lunch;
        this.dinner = dinner;
    }

    public int total() { return breakfast + lunch + dinner; }

    public boolean isEmpty() { return total() == 0; }

    /** Document id used in the database: one entry per member per day. */
    public static String key(String memberId, LocalDate date) { return memberId + "_" + date; }
}
