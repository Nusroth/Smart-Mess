package com.nusroth.smartmess.core;

/** A person who eats in the mess. uid links them to a login account, or is null if they don't use the app. */
public final class Member {
    public final String id;
    public final String name;
    public final String phone;
    public final boolean active;
    public final String uid;

    public Member(String id, String name, String phone, boolean active, String uid) {
        this.id = id;
        this.name = name == null ? "" : name;
        this.phone = phone == null ? "" : phone;
        this.active = active;
        this.uid = uid;
    }

    public boolean hasAccount() { return uid != null && !uid.isEmpty(); }
}
