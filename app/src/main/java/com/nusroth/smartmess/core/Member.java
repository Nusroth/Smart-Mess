package com.nusroth.smartmess.core;

/** A person who eats in the mess. */
public final class Member {
    public final long id;
    public final String name;
    public final String phone;
    public final boolean active;

    public Member(long id, String name, String phone, boolean active) {
        this.id = id;
        this.name = name;
        this.phone = phone;
        this.active = active;
    }
}
