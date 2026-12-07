package com.nusroth.smartmess.core;

import java.time.LocalDate;

/** Money a member gives to the mess fund (kept by the manager). */
public final class Deposit {
    public final String id;
    public final String memberId;
    public final LocalDate date;
    public final long amountPaisa;

    public Deposit(String id, String memberId, LocalDate date, long amountPaisa) {
        if (amountPaisa <= 0) throw new IllegalArgumentException("amount must be positive");
        this.id = id;
        this.memberId = memberId;
        this.date = date;
        this.amountPaisa = amountPaisa;
    }
}
