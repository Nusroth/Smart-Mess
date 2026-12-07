package com.nusroth.smartmess.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.nusroth.smartmess.R;
import com.nusroth.smartmess.core.Expense;
import com.nusroth.smartmess.core.Member;
import com.nusroth.smartmess.core.Money;
import com.nusroth.smartmess.data.MessStore;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Bazar (food shopping, shared by meals) and bills (rent, gas, internet..., shared equally). */
public class ExpensesFragment extends Fragment implements MainActivity.Refreshable {
    private final MessStore store = MessStore.get();
    private ExtendedFloatingActionButton fab;
    private RowAdapter adapter;
    private RecyclerView list;
    private TextView empty, header;
    private final List<Expense> expenses = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        View v = inflater.inflate(R.layout.fragment_list, container, false);
        list = v.findViewById(R.id.list);
        empty = v.findViewById(R.id.empty);
        header = v.findViewById(R.id.header);
        empty.setText(R.string.expenses_empty);

        adapter = new RowAdapter(row -> {
            if (!store.isAdmin()) return;
            for (Expense e : expenses) if (e.id.equals(row.id)) edit(e);
        });
        list.setAdapter(adapter);

        fab = v.findViewById(R.id.fab);
        fab.setText(R.string.add_expense);
        fab.setOnClickListener(x -> edit(null));
        return v;
    }

    @Override
    public void onResume() {
        super.onResume();
        refresh();
    }

    private YearMonth month() {
        return ((MainActivity) requireActivity()).month();
    }

    @Override
    public void refresh() {
        if (!Ui.ready(this)) return;
        fab.setVisibility(store.isAdmin() ? View.VISIBLE : View.GONE);
        adapter.setClickable(store.isAdmin());
        expenses.clear();
        expenses.addAll(store.data().expenses(month()));
        Map<String, String> names = store.data().names();
        long bazar = 0, bills = 0;
        List<RowAdapter.Row> rows = new ArrayList<>();
        for (Expense e : expenses) {
            if (e.kind == Expense.Kind.BAZAR) bazar += e.amountPaisa; else bills += e.amountPaisa;
            String kind = getString(e.kind == Expense.Kind.BAZAR ? R.string.kind_bazar : R.string.kind_bill);
            String title = e.note.isEmpty() ? kind : e.note;
            String payer = e.paidBy == null ? getString(R.string.paid_from_fund)
                    : getString(R.string.paid_by_name, names.getOrDefault(e.paidBy, "?"));
            String sub = e.note.isEmpty()
                    ? e.date.format(Ui.DAY) + "\n" + payer
                    : kind + ", " + e.date.format(Ui.DAY) + "\n" + payer;
            rows.add(new RowAdapter.Row(e.id, title, sub, Money.format(e.amountPaisa), 0));
        }
        adapter.submit(rows);
        header.setText(getString(R.string.expenses_header, Money.format(bazar), Money.format(bills)));
        header.setVisibility(expenses.isEmpty() ? View.GONE : View.VISIBLE);
        Ui.empty(list, empty, expenses.isEmpty());
    }

    private void edit(@Nullable Expense expense) {
        List<Member> members = store.data().members();
        View form = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_expense, null, false);
        MaterialButtonToggleGroup kind = form.findViewById(R.id.kind);
        TextInputLayout amountBox = form.findViewById(R.id.amount_box);
        TextInputEditText amount = form.findViewById(R.id.amount);
        TextInputEditText note = form.findViewById(R.id.note);
        Button dateButton = form.findViewById(R.id.date);
        Spinner payer = form.findViewById(R.id.payer);

        // payer choices: the fund first, then members (inactive ones only if they paid this one)
        List<String> payerIds = new ArrayList<>();
        List<String> payerNames = new ArrayList<>();
        payerIds.add(null);
        payerNames.add(getString(R.string.mess_fund));
        for (Member m : members) {
            if (m.active || (expense != null && m.id.equals(expense.paidBy))) {
                payerIds.add(m.id);
                payerNames.add(m.name);
            }
        }
        ArrayAdapter<String> payerAdapter = new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_item, payerNames);
        payerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        payer.setAdapter(payerAdapter);

        final LocalDate[] date = {defaultDate()};
        if (expense != null) {
            kind.check(expense.kind == Expense.Kind.BAZAR ? R.id.kind_bazar : R.id.kind_bill);
            amount.setText(Money.toInput(expense.amountPaisa));
            note.setText(expense.note);
            date[0] = expense.date;
            payer.setSelection(Math.max(0, payerIds.indexOf(expense.paidBy)));
        } else {
            kind.check(R.id.kind_bazar);
        }
        dateButton.setText(date[0].format(Ui.DAY));
        dateButton.setOnClickListener(x -> Ui.pickDate(requireContext(), date[0], d -> {
            date[0] = d;
            dateButton.setText(d.format(Ui.DAY));
        }));

        MaterialAlertDialogBuilder b = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(expense == null ? R.string.add_expense : R.string.edit_expense)
                .setView(form)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save, null);
        if (expense != null) b.setNeutralButton(R.string.delete, null);
        AlertDialog dialog = b.show();

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(x -> {
            long paisa = Money.parse(MembersFragment.text(amount));
            if (paisa <= 0) {
                amountBox.setError(getString(R.string.error_amount));
                return;
            }
            Expense.Kind k = kind.getCheckedButtonId() == R.id.kind_bill ? Expense.Kind.BILL : Expense.Kind.BAZAR;
            String paidBy = payerIds.get(Math.max(0, payer.getSelectedItemPosition()));
            store.saveExpense(expense == null ? null : expense.id, k, date[0], paisa, MembersFragment.text(note), paidBy);
            dialog.dismiss();
            afterSave(date[0]);
        });

        if (expense != null) {
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(x -> {
                dialog.dismiss();
                Ui.confirm(requireContext(), getString(R.string.confirm_delete_expense),
                        getString(R.string.delete), () -> {
                            store.deleteExpense(expense.id);
                        });
            });
        }
    }

    /** Today when viewing this month, else the 1st of the month being viewed. */
    private LocalDate defaultDate() {
        LocalDate today = LocalDate.now();
        return YearMonth.from(today).equals(month()) ? today : month().atDay(1);
    }

    /** Shows the month the expense was saved in. */
    private void afterSave(LocalDate date) {
        MainActivity a = (MainActivity) requireActivity();
        if (!YearMonth.from(date).equals(a.month())) a.setMonth(YearMonth.from(date));
    }
}
