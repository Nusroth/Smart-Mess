package com.nusroth.smartmess.data;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.firestore.WriteBatch;

import java.security.SecureRandom;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Sign-in accounts and which mess each one belongs to.
 * users/{uid}: name, phone, email, messId, role ("admin" = manager, "member")
 */
public final class Accounts {
    private Accounts() { }

    public static final String ADMIN = "admin";
    public static final String MEMBER = "member";

    /** Join codes avoid look-alike characters (0/O, 1/I). */
    private static final String CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    public static final class Profile {
        public final String uid, name, phone, email, messId, role;

        Profile(String uid, String name, String phone, String email, String messId, String role) {
            this.uid = uid;
            this.name = name == null ? "" : name;
            this.phone = phone == null ? "" : phone;
            this.email = email == null ? "" : email;
            this.messId = messId;
            this.role = role;
        }

        public boolean hasMess() { return messId != null && !messId.isEmpty(); }
        public boolean isAdmin() { return ADMIN.equals(role); }
    }

    public interface Result<T> {
        void ok(T value);
        void failed(Exception e);
    }

    private static FirebaseFirestore db() { return FirebaseFirestore.getInstance(); }

    private static DocumentReference userDoc(String uid) { return db().collection("users").document(uid); }

    public static FirebaseUser currentUser() { return FirebaseAuth.getInstance().getCurrentUser(); }

    /** Reads the signed-in user's profile, creating it from the account if it doesn't exist yet (first Google sign-in). */
    public static void loadProfile(Result<Profile> result) {
        FirebaseUser user = currentUser();
        if (user == null) {
            result.failed(new IllegalStateException("Not signed in"));
            return;
        }
        userDoc(user.getUid()).get().addOnSuccessListener(doc -> {
            if (doc.exists()) {
                result.ok(new Profile(user.getUid(), doc.getString("name"), doc.getString("phone"),
                        doc.getString("email"), doc.getString("messId"), doc.getString("role")));
            } else {
                String name = user.getDisplayName() == null ? "" : user.getDisplayName();
                saveProfile(name, "", (ok) -> result.ok(new Profile(user.getUid(), name, "", user.getEmail(), null, null)),
                        result::failed);
            }
        }).addOnFailureListener(result::failed);
    }

    public interface Done { void done(Void v); }
    public interface Failed { void failed(Exception e); }

    /** Saves name and phone for the signed-in account (keeps mess and role). */
    public static void saveProfile(String name, String phone, Done done, Failed failed) {
        FirebaseUser user = currentUser();
        if (user == null) {
            failed.failed(new IllegalStateException("Not signed in"));
            return;
        }
        Map<String, Object> m = new HashMap<>();
        m.put("name", name);
        m.put("phone", phone);
        m.put("email", user.getEmail() == null ? "" : user.getEmail());
        userDoc(user.getUid()).set(m, SetOptions.merge())
                .addOnSuccessListener(done::done)
                .addOnFailureListener(failed::failed);
    }

    static String newCode() {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < 6; i++) s.append(CODE_CHARS.charAt(RANDOM.nextInt(CODE_CHARS.length())));
        return s.toString();
    }

    /** Makes a new mess with this user as its manager. Gives back the join code. */
    public static void createMess(Profile me, String messName, Result<String> result) {
        tryCreate(me, messName, result, 5);
    }

    private static void tryCreate(Profile me, String messName, Result<String> result, int triesLeft) {
        String code = newCode();
        DocumentReference mess = db().collection("messes").document(code);
        mess.get().addOnSuccessListener(existing -> {
            if (existing.exists()) {
                if (triesLeft > 1) tryCreate(me, messName, result, triesLeft - 1);
                else result.failed(new IllegalStateException("Couldn't make a free code, try again"));
                return;
            }
            WriteBatch batch = db().batch();
            Map<String, Object> m = new HashMap<>();
            m.put("name", messName);
            m.put("ownerUid", me.uid);
            m.put("createdAt", FieldValue.serverTimestamp());
            batch.set(mess, m);
            batch.set(mess.collection("members").document(me.uid), memberMap(me));
            Map<String, Object> u = new HashMap<>();
            u.put("messId", code);
            u.put("role", ADMIN);
            batch.set(userDoc(me.uid), u, SetOptions.merge());
            batch.commit().addOnSuccessListener(v -> result.ok(code)).addOnFailureListener(result::failed);
        }).addOnFailureListener(result::failed);
    }

    /** Joins an existing mess as a member, using the manager's code. */
    public static void joinMess(Profile me, String rawCode, Result<String> result) {
        String code = rawCode.trim().toUpperCase(Locale.ROOT);
        if (code.length() != 6) {
            result.failed(new IllegalArgumentException("wrong code"));
            return;
        }
        DocumentReference mess = db().collection("messes").document(code);
        mess.get().addOnSuccessListener(doc -> {
            if (!doc.exists()) {
                result.failed(new IllegalArgumentException("wrong code"));
                return;
            }
            WriteBatch batch = db().batch();
            batch.set(mess.collection("members").document(me.uid), memberMap(me));
            Map<String, Object> u = new HashMap<>();
            u.put("messId", code);
            u.put("role", MEMBER);
            batch.set(userDoc(me.uid), u, SetOptions.merge());
            batch.commit().addOnSuccessListener(v -> result.ok(code)).addOnFailureListener(result::failed);
        }).addOnFailureListener(result::failed);
    }

    private static Map<String, Object> memberMap(Profile me) {
        Map<String, Object> m = new HashMap<>();
        m.put("name", me.name.isEmpty() ? me.email : me.name);
        m.put("phone", me.phone);
        m.put("active", true);
        m.put("uid", me.uid);
        return m;
    }

    /** Leaves the mess on this account (the mess and its records stay). */
    public static void leaveMess(Done done, Failed failed) {
        FirebaseUser user = currentUser();
        if (user == null) return;
        Map<String, Object> u = new HashMap<>();
        u.put("messId", FieldValue.delete());
        u.put("role", FieldValue.delete());
        userDoc(user.getUid()).update(u).addOnSuccessListener(done::done).addOnFailureListener(failed::failed);
    }

    public static void signOut() {
        MessStore.get().close();
        FirebaseAuth.getInstance().signOut();
    }
}
