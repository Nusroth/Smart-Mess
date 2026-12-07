package com.nusroth.smartmess.ui;

import android.app.DatePickerDialog;
import android.content.Context;
import android.view.View;
import android.widget.TextView;

import androidx.fragment.app.Fragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.nusroth.smartmess.R;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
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

    /** False until the mess has loaded (the screen is then refreshed again). */
    static boolean ready(Fragment f) {
        return f.isAdded() && f.getView() != null && f.getActivity() instanceof MainActivity
                && ((MainActivity) f.getActivity()).isReady();
    }

    /** Shows the empty message when there is nothing in the list. */
    static void empty(View list, TextView message, boolean isEmpty) {
        list.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
        message.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
    }
}
