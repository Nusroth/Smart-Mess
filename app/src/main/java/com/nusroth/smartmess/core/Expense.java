package com.nusroth.smartmess.core;

import java.time.LocalDate;

/**
 * Money spent for the mess.
 * BAZAR is food shopping: its total divided by all meals gives the meal rate.
 * BILL is a shared fixed cost (rent, gas, internet, cook), split equally between active members.
 * paidBy is the member who paid from their own pocket, or null when it was paid from the mess fund.
 */
public final class Expense {
    public enum Kind { BAZAR, BILL }

    public final long id;
    public final Kind kind;
    public final LocalDate date;
    public final long amountPaisa;
    public final String note;
    public final Long paidBy;

    public Expense(long id, Kind kind, LocalDate date, long amountPaisa, String note, Long paidBy) {
        if (amountPaisa <= 0) throw new IllegalArgumentException("amount must be positive");
        this.id = id;
        this.kind = kind;
        this.date = date;
        this.amountPaisa = amountPaisa;
        this.note = note;
        this.paidBy = paidBy;
    }
}
