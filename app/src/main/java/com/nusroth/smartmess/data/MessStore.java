package com.nusroth.smartmess.data;

import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.WriteBatch;
import com.nusroth.smartmess.core.Deposit;
import com.nusroth.smartmess.core.Expense;
import com.nusroth.smartmess.core.MealEntry;
import com.nusroth.smartmess.core.Member;
import com.nusroth.smartmess.core.MessData;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * The open mess, kept in step with Firestore.
 *
 * Firestore layout (one mess = one document, its code is the document id):
 *   messes/{code}                 name, ownerUid
 *   messes/{code}/members/{id}    name, phone, active, uid
 *   messes/{code}/meals/{memberId_date}  memberId, date, breakfast, lunch, dinner
 *   messes/{code}/expenses/{id}   kind, date, amount (paisa), note, paidBy
 *   messes/{code}/deposits/{id}   memberId, date, amount (paisa)
 *
 * Live listeners copy every change into {@link MessData}; screens read from there.
 * Firestore keeps a copy on the phone, so it also works offline and syncs later.
 */
public final class MessStore {
    public interface Listener { void onChanged(); }
    public interface ErrorListener { void onError(Exception e); }

    private static MessStore instance;

    public static synchronized MessStore get() {
        if (instance == null) instance = new MessStore();
        return instance;
    }

    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final MessData data = new MessData();
    private final List<ListenerRegistration> registrations = new ArrayList<>();
    private final List<Listener> listeners = new CopyOnWriteArrayList<>();
    private ErrorListener errorListener;

    private String messId;
    private String messName = "";
    private String uid;
    private boolean admin;

    private MessStore() { }

    // ---------- opening and closing ----------

    public void open(String messId, String uid, boolean admin) {
        if (messId.equals(this.messId) && uid.equals(this.uid)) {
            this.admin = admin;
            return;
        }
        close();
        this.messId = messId;
        this.uid = uid;
        this.admin = admin;
        DocumentReference mess = db.collection("messes").document(messId);

        registrations.add(mess.addSnapshotListener((snap, e) -> {
            if (e != null) { fail(e); return; }
            if (snap != null && snap.exists()) {
                messName = text(snap, "name");
                changed();
            }
        }));
        registrations.add(mess.collection("members").addSnapshotListener((snap, e) -> {
            if (e != null) { fail(e); return; }
            List<Member> list = new ArrayList<>();
            for (DocumentSnapshot d : docs(snap)) {
                list.add(new Member(d.getId(), text(d, "name"), text(d, "phone"),
                        !Boolean.FALSE.equals(d.getBoolean("active")), d.getString("uid")));
            }
            data.setMembers(list);
            changed();
        }));
        registrations.add(mess.collection("meals").addSnapshotListener((snap, e) -> {
            if (e != null) { fail(e); return; }
            List<MealEntry> list = new ArrayList<>();
            for (DocumentSnapshot d : docs(snap)) {
                LocalDate date = date(d);
                String member = d.getString("memberId");
                if (date == null || member == null) continue;
                list.add(new MealEntry(member, date, count(d, "breakfast"), count(d, "lunch"), count(d, "dinner")));
            }
            data.setMeals(list);
            changed();
        }));
        registrations.add(mess.collection("expenses").addSnapshotListener((snap, e) -> {
            if (e != null) { fail(e); return; }
            List<Expense> list = new ArrayList<>();
            for (DocumentSnapshot d : docs(snap)) {
                LocalDate date = date(d);
                long amount = amount(d);
                if (date == null || amount <= 0) continue;
                Expense.Kind kind = "BILL".equals(d.getString("kind")) ? Expense.Kind.BILL : Expense.Kind.BAZAR;
                list.add(new Expense(d.getId(), kind, date, amount, text(d, "note"), d.getString("paidBy")));
            }
            data.setExpenses(list);
            changed();
        }));
        registrations.add(mess.collection("deposits").addSnapshotListener((snap, e) -> {
            if (e != null) { fail(e); return; }
            List<Deposit> list = new ArrayList<>();
            for (DocumentSnapshot d : docs(snap)) {
                LocalDate date = date(d);
                long amount = amount(d);
                String member = d.getString("memberId");
                if (date == null || amount <= 0 || member == null) continue;
                list.add(new Deposit(d.getId(), member, date, amount));
            }
            data.setDeposits(list);
            changed();
        }));
    }

    public void close() {
        for (ListenerRegistration r : registrations) r.remove();
        registrations.clear();
        messId = null;
        uid = null;
        admin = false;
        messName = "";
        data.setMembers(new ArrayList<>());
        data.setMeals(new ArrayList<>());
        data.setExpenses(new ArrayList<>());
        data.setDeposits(new ArrayList<>());
    }

    public void addListener(Listener l) { listeners.add(l); }
    public void removeListener(Listener l) { listeners.remove(l); }
    public void setErrorListener(ErrorListener l) { errorListener = l; }

    private void changed() {
        for (Listener l : listeners) l.onChanged();
    }

    private void fail(Exception e) {
        if (errorListener != null) errorListener.onError(e);
    }

    // ---------- who is using the app ----------

    public MessData data() { return data; }
    public String messId() { return messId; }
    public String messName() { return messName; }
    public boolean isAdmin() { return admin; }

    /** The manager can change anything; a member can only tick their own meals. */
    public boolean canEditMeals(Member m) {
        return admin || (uid != null && uid.equals(m.uid));
    }

    // ---------- writes (the manager, except meals) ----------

    private CollectionReference col(String name) {
        return db.collection("messes").document(messId).collection(name);
    }

    private <T> Task<T> watch(Task<T> task) {
        return task.addOnFailureListener(this::fail);
    }

    public void addMember(String name, String phone) {
        Map<String, Object> m = new HashMap<>();
        m.put("name", name);
        m.put("phone", phone);
        m.put("active", true);
        m.put("uid", null);
        watch(col("members").document().set(m));
    }

    public void updateMember(String id, String name, String phone, boolean active) {
        Map<String, Object> m = new HashMap<>();
        m.put("name", name);
        m.put("phone", phone);
        m.put("active", active);
        watch(col("members").document(id).update(m));
    }

    public void deleteMember(String id) {
        watch(col("members").document(id).delete());
    }

    public void setMeals(MealEntry e) {
        DocumentReference ref = col("meals").document(MealEntry.key(e.memberId, e.date));
        if (e.isEmpty()) {
            watch(ref.delete());
            return;
        }
        watch(ref.set(mealMap(e)));
    }

    public void setMeals(List<MealEntry> entries) {
        if (entries.isEmpty()) return;
        WriteBatch batch = db.batch();
        for (MealEntry e : entries) batch.set(col("meals").document(MealEntry.key(e.memberId, e.date)), mealMap(e));
        watch(batch.commit());
    }

    private static Map<String, Object> mealMap(MealEntry e) {
        Map<String, Object> m = new HashMap<>();
        m.put("memberId", e.memberId);
        m.put("date", e.date.toString());
        m.put("breakfast", e.breakfast);
        m.put("lunch", e.lunch);
        m.put("dinner", e.dinner);
        return m;
    }

    /** id null = new expense. */
    public void saveExpense(String id, Expense.Kind kind, LocalDate date, long amount, String note, String paidBy) {
        Map<String, Object> m = new HashMap<>();
        m.put("kind", kind.name());
        m.put("date", date.toString());
        m.put("amount", amount);
        m.put("note", note);
        m.put("paidBy", paidBy);
        DocumentReference ref = id == null ? col("expenses").document() : col("expenses").document(id);
        watch(ref.set(m));
    }

    public void deleteExpense(String id) {
        watch(col("expenses").document(id).delete());
    }

    /** id null = new deposit. */
    public void saveDeposit(String id, String memberId, LocalDate date, long amount) {
        Map<String, Object> m = new HashMap<>();
        m.put("memberId", memberId);
        m.put("date", date.toString());
        m.put("amount", amount);
        DocumentReference ref = id == null ? col("deposits").document() : col("deposits").document(id);
        watch(ref.set(m));
    }

    public void deleteDeposit(String id) {
        watch(col("deposits").document(id).delete());
    }

    // ---------- reading documents safely ----------

    private static List<DocumentSnapshot> docs(QuerySnapshot snap) {
        return snap == null ? new ArrayList<>() : snap.getDocuments();
    }

    private static String text(DocumentSnapshot d, String field) {
        String s = d.getString(field);
        return s == null ? "" : s;
    }

    private static int count(DocumentSnapshot d, String field) {
        Long v = d.getLong(field);
        return v == null ? 0 : (int) Math.max(0, Math.min(20, v));
    }

    private static long amount(DocumentSnapshot d) {
        Long v = d.getLong("amount");
        return v == null ? 0 : v;
    }

    private static LocalDate date(DocumentSnapshot d) {
        try {
            String s = d.getString("date");
            return s == null ? null : LocalDate.parse(s);
        } catch (RuntimeException e) {
            return null;
        }
    }
}
