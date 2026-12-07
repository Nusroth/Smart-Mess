package com.nusroth.smartmess.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteDatabase;

import com.nusroth.smartmess.core.Deposit;
import com.nusroth.smartmess.core.Expense;
import com.nusroth.smartmess.core.Member;
import com.nusroth.smartmess.core.MessCalculator;
import com.nusroth.smartmess.core.MonthReport;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** All reads and writes go through here. The data is small, so calls are synchronous. */
public final class MessRepository {
    private static MessRepository instance;
    private final MessDbHelper helper;

    private MessRepository(Context context) {
        helper = new MessDbHelper(context);
    }

    public static synchronized MessRepository get(Context context) {
        if (instance == null) instance = new MessRepository(context);
        return instance;
    }

    private SQLiteDatabase db() { return helper.getWritableDatabase(); }

    private static String[] monthRange(YearMonth month) {
        return new String[]{month.atDay(1).toString(), month.atEndOfMonth().toString()};
    }

    // ---------- members ----------

    public List<Member> members() {
        List<Member> out = new ArrayList<>();
        try (Cursor c = db().rawQuery("SELECT id, name, phone, active FROM members ORDER BY active DESC, name COLLATE NOCASE", null)) {
            while (c.moveToNext()) out.add(new Member(c.getLong(0), c.getString(1), c.getString(2), c.getInt(3) == 1));
        }
        return out;
    }

    public List<Member> activeMembers() {
        List<Member> out = new ArrayList<>();
        for (Member m : members()) if (m.active) out.add(m);
        return out;
    }

    public long addMember(String name, String phone) {
        ContentValues v = new ContentValues();
        v.put("name", name.trim());
        v.put("phone", phone.trim());
        v.put("active", 1);
        return db().insertOrThrow("members", null, v);
    }

    public void updateMember(long id, String name, String phone, boolean active) {
        ContentValues v = new ContentValues();
        v.put("name", name.trim());
        v.put("phone", phone.trim());
        v.put("active", active ? 1 : 0);
        db().update("members", v, "id = ?", new String[]{String.valueOf(id)});
    }

    /** True when the member has any meals, deposits or payments, so deleting would change old months. */
    public boolean memberHasRecords(long id) {
        String[] a = {String.valueOf(id)};
        return DatabaseUtils.longForQuery(db(), "SELECT COUNT(*) FROM meals WHERE member_id = ?", a) > 0
                || DatabaseUtils.longForQuery(db(), "SELECT COUNT(*) FROM deposits WHERE member_id = ?", a) > 0
                || DatabaseUtils.longForQuery(db(), "SELECT COUNT(*) FROM expenses WHERE paid_by = ?", a) > 0;
    }

    public void deleteMember(long id) {
        db().delete("members", "id = ?", new String[]{String.valueOf(id)});
    }

    // ---------- meals ----------

    public Map<Long, Double> mealsOn(LocalDate date) {
        Map<Long, Double> out = new HashMap<>();
        try (Cursor c = db().rawQuery("SELECT member_id, count FROM meals WHERE date = ?", new String[]{date.toString()})) {
            while (c.moveToNext()) out.put(c.getLong(0), c.getDouble(1));
        }
        return out;
    }

    public void setMeals(long memberId, LocalDate date, double count) {
        if (count <= 0) {
            db().delete("meals", "member_id = ? AND date = ?", new String[]{String.valueOf(memberId), date.toString()});
            return;
        }
        ContentValues v = new ContentValues();
        v.put("member_id", memberId);
        v.put("date", date.toString());
        v.put("count", count);
        db().insertWithOnConflict("meals", null, v, SQLiteDatabase.CONFLICT_REPLACE);
    }

    /** Copies the previous day's meals onto this day for members that have nothing entered yet. */
    public int copyPreviousDay(LocalDate date) {
        Map<Long, Double> today = mealsOn(date);
        Map<Long, Double> before = mealsOn(date.minusDays(1));
        int copied = 0;
        SQLiteDatabase db = db();
        db.beginTransaction();
        try {
            for (Map.Entry<Long, Double> e : before.entrySet()) {
                if (!today.containsKey(e.getKey())) {
                    setMeals(e.getKey(), date, e.getValue());
                    copied++;
                }
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        return copied;
    }

    public Map<Long, Double> mealTotals(YearMonth month) {
        Map<Long, Double> out = new HashMap<>();
        try (Cursor c = db().rawQuery("SELECT member_id, SUM(count) FROM meals WHERE date BETWEEN ? AND ? GROUP BY member_id",
                monthRange(month))) {
            while (c.moveToNext()) out.put(c.getLong(0), c.getDouble(1));
        }
        return out;
    }

    // ---------- expenses ----------

    public List<Expense> expenses(YearMonth month) {
        List<Expense> out = new ArrayList<>();
        try (Cursor c = db().rawQuery("SELECT id, kind, date, amount, note, paid_by FROM expenses " +
                "WHERE date BETWEEN ? AND ? ORDER BY date DESC, id DESC", monthRange(month))) {
            while (c.moveToNext()) {
                out.add(new Expense(c.getLong(0), Expense.Kind.valueOf(c.getString(1)), LocalDate.parse(c.getString(2)),
                        c.getLong(3), c.getString(4), c.isNull(5) ? null : c.getLong(5)));
            }
        }
        return out;
    }

    private static ContentValues expenseValues(Expense.Kind kind, LocalDate date, long amount, String note, Long paidBy) {
        ContentValues v = new ContentValues();
        v.put("kind", kind.name());
        v.put("date", date.toString());
        v.put("amount", amount);
        v.put("note", note.trim());
        if (paidBy == null) v.putNull("paid_by"); else v.put("paid_by", paidBy);
        return v;
    }

    public void addExpense(Expense.Kind kind, LocalDate date, long amount, String note, Long paidBy) {
        db().insertOrThrow("expenses", null, expenseValues(kind, date, amount, note, paidBy));
    }

    public void updateExpense(long id, Expense.Kind kind, LocalDate date, long amount, String note, Long paidBy) {
        db().update("expenses", expenseValues(kind, date, amount, note, paidBy), "id = ?", new String[]{String.valueOf(id)});
    }

    public void deleteExpense(long id) {
        db().delete("expenses", "id = ?", new String[]{String.valueOf(id)});
    }

    // ---------- deposits ----------

    public List<Deposit> deposits(YearMonth month) {
        List<Deposit> out = new ArrayList<>();
        try (Cursor c = db().rawQuery("SELECT id, member_id, date, amount FROM deposits " +
                "WHERE date BETWEEN ? AND ? ORDER BY date DESC, id DESC", monthRange(month))) {
            while (c.moveToNext()) {
                out.add(new Deposit(c.getLong(0), c.getLong(1), LocalDate.parse(c.getString(2)), c.getLong(3)));
            }
        }
        return out;
    }

    private static ContentValues depositValues(long memberId, LocalDate date, long amount) {
        ContentValues v = new ContentValues();
        v.put("member_id", memberId);
        v.put("date", date.toString());
        v.put("amount", amount);
        return v;
    }

    public void addDeposit(long memberId, LocalDate date, long amount) {
        db().insertOrThrow("deposits", null, depositValues(memberId, date, amount));
    }

    public void updateDeposit(long id, long memberId, LocalDate date, long amount) {
        db().update("deposits", depositValues(memberId, date, amount), "id = ?", new String[]{String.valueOf(id)});
    }

    public void deleteDeposit(long id) {
        db().delete("deposits", "id = ?", new String[]{String.valueOf(id)});
    }

    // ---------- report ----------

    public MonthReport report(YearMonth month) {
        return MessCalculator.calculate(members(), mealTotals(month), expenses(month), deposits(month));
    }
}
