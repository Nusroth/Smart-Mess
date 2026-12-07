package com.nusroth.smartmess.data;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

/** Local database. Dates are stored as ISO text (2026-12-08), money as whole paisa. */
public final class MessDbHelper extends SQLiteOpenHelper {
    private static final String NAME = "smart_mess.db";
    private static final int VERSION = 1;

    public MessDbHelper(Context context) {
        super(context.getApplicationContext(), NAME, null, VERSION);
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        db.setForeignKeyConstraintsEnabled(true);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE members (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "name TEXT NOT NULL," +
                "phone TEXT NOT NULL DEFAULT ''," +
                "active INTEGER NOT NULL DEFAULT 1)");
        db.execSQL("CREATE TABLE meals (" +
                "member_id INTEGER NOT NULL REFERENCES members(id) ON DELETE CASCADE," +
                "date TEXT NOT NULL," +
                "count REAL NOT NULL," +
                "PRIMARY KEY (member_id, date))");
        db.execSQL("CREATE TABLE expenses (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "kind TEXT NOT NULL," +
                "date TEXT NOT NULL," +
                "amount INTEGER NOT NULL CHECK (amount > 0)," +
                "note TEXT NOT NULL DEFAULT ''," +
                "paid_by INTEGER REFERENCES members(id) ON DELETE SET NULL)");
        db.execSQL("CREATE TABLE deposits (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "member_id INTEGER NOT NULL REFERENCES members(id) ON DELETE CASCADE," +
                "date TEXT NOT NULL," +
                "amount INTEGER NOT NULL CHECK (amount > 0))");
        db.execSQL("CREATE INDEX meals_date ON meals(date)");
        db.execSQL("CREATE INDEX expenses_date ON expenses(date)");
        db.execSQL("CREATE INDEX deposits_date ON deposits(date)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // version 1 is the first schema; future versions add migrations here
    }
}
