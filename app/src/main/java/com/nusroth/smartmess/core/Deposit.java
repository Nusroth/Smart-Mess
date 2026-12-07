package com.nusroth.smartmess.core;

import java.time.LocalDate;

/** Money a member gives to the mess fund (kept by the manager). */
public final class Deposit {
    public final long id;
    public final long memberId;
    public final LocalDate date;
    public final long amountPaisa;

    public Deposit(long id, long memberId, LocalDate date, long amountPaisa) {
        if (amountPaisa <= 0) throw new IllegalArgumentException("amount must be positive");
        this.id = id;
        this.memberId = memberId;
        this.date = date;
        this.amountPaisa = amountPaisa;
    }
}
