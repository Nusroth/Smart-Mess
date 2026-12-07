package com.nusroth.smartmess.ui;

import android.app.DatePickerDialog;
import android.content.Context;
import android.view.View;
import android.widget.TextView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.nusroth.smartmess.R;
import com.nusroth.smartmess.core.Member;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/** Small helpers shared by the screens. */
final class Ui {
    private Ui() { }

    static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);
    static final DateTimeFormatter DAY_WITH_WEEKDAY = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH);

    static void pickDate(Context context, LocalDate start, Consumer<LocalDate> onPicked) {
        new DatePickerDialog(context, (view, y, m, d) -> onPicked.accept(LocalDate.of(y, m + 1, d)),
                start.getYear(), start.getMonthValue() - 1, start.getDayOfMonth()).show();
    }

    static void confirm(Context context, String message, String action, Runnable onYes) {
        new MaterialAlertDialogBuilder(context)
                .setMessage(message)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(action, (d, w) -> onYes.run())
                .show();
    }

    static Map<Long, String> names(List<Member> members) {
        Map<Long, String> out = new HashMap<>();
        for (Member m : members) out.put(m.id, m.name);
        return out;
    }

    /** Shows the empty message when there is nothing in the list. */
    static void empty(View list, TextView message, boolean isEmpty) {
        list.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
        message.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
    }
}
