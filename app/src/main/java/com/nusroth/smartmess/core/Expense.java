package com.nusroth.smartmess.core;

import java.time.LocalDate;

/**
 * Money spent for the mess.
 * BAZAR is food shopping: its total divided by all meals gives the meal rate.
 * BILL is a shared fixed cost (rent, gas, internet, cook), split equally between the members of that month.
 * paidBy is the member who paid from their own pocket, or null when it was paid from the mess fund.
 */
public final class Expense {
    public enum Kind { BAZAR, BILL }

    public final String id;
    public final Kind kind;
    public final LocalDate date;
    public final long amountPaisa;
    public final String note;
    public final String paidBy;

    public Expense(String id, Kind kind, LocalDate date, long amountPaisa, String note, String paidBy) {
        if (amountPaisa <= 0) throw new IllegalArgumentException("amount must be positive");
        this.id = id;
        this.kind = kind;
        this.date = date;
        this.amountPaisa = amountPaisa;
        this.note = note == null ? "" : note;
        this.paidBy = paidBy;
    }
}
