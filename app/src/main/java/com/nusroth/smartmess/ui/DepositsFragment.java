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

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.nusroth.smartmess.R;
import com.nusroth.smartmess.core.Deposit;
import com.nusroth.smartmess.core.Member;
import com.nusroth.smartmess.core.Money;
import com.nusroth.smartmess.data.MessStore;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Money members hand to the manager for the mess fund. */
public class DepositsFragment extends Fragment implements MainActivity.Refreshable {
    private final MessStore store = MessStore.get();
    private ExtendedFloatingActionButton fab;
    private RowAdapter adapter;
    private RecyclerView list;
    private TextView empty, header;
    private final List<Deposit> deposits = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        View v = inflater.inflate(R.layout.fragment_list, container, false);
        list = v.findViewById(R.id.list);
        empty = v.findViewById(R.id.empty);
        header = v.findViewById(R.id.header);
        empty.setText(R.string.deposits_empty);

        adapter = new RowAdapter(row -> {
            if (!store.isAdmin()) return;
            for (Deposit d : deposits) if (d.id.equals(row.id)) edit(d);
        });
        list.setAdapter(adapter);

        fab = v.findViewById(R.id.fab);
        fab.setText(R.string.add_deposit);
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
        deposits.clear();
        deposits.addAll(store.data().deposits(month()));
        Map<String, String> names = store.data().names();
        long total = 0;
        List<RowAdapter.Row> rows = new ArrayList<>();
        for (Deposit d : deposits) {
            total += d.amountPaisa;
            rows.add(new RowAdapter.Row(d.id, names.getOrDefault(d.memberId, "?"), d.date.format(Ui.DAY),
                    Money.format(d.amountPaisa), 0));
        }
        adapter.submit(rows);
        header.setText(getString(R.string.deposits_header, Money.format(total)));
        header.setVisibility(deposits.isEmpty() ? View.GONE : View.VISIBLE);
        Ui.empty(list, empty, deposits.isEmpty());
    }

    private void edit(@Nullable Deposit deposit) {
        List<String> ids = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        for (Member m : store.data().members()) {
            if (m.active || (deposit != null && deposit.memberId.equals(m.id))) {
                ids.add(m.id);
                labels.add(m.name);
            }
        }
        if (ids.isEmpty()) {
            Snackbar.make(requireView(), R.string.add_members_first, Snackbar.LENGTH_LONG).show();
            return;
        }

        View form = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_deposit, null, false);
        Spinner member = form.findViewById(R.id.member);
        TextInputLayout amountBox = form.findViewById(R.id.amount_box);
        TextInputEditText amount = form.findViewById(R.id.amount);
        Button dateButton = form.findViewById(R.id.date);

        ArrayAdapter<String> memberAdapter = new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_item, labels);
        memberAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        member.setAdapter(memberAdapter);

        LocalDate today = LocalDate.now();
        final LocalDate[] date = {YearMonth.from(today).equals(month()) ? today : month().atDay(1)};
        if (deposit != null) {
            member.setSelection(Math.max(0, ids.indexOf(deposit.memberId)));
            amount.setText(Money.toInput(deposit.amountPaisa));
            date[0] = deposit.date;
        }
        dateButton.setText(date[0].format(Ui.DAY));
        dateButton.setOnClickListener(x -> Ui.pickDate(requireContext(), date[0], d -> {
            date[0] = d;
            dateButton.setText(d.format(Ui.DAY));
        }));

        MaterialAlertDialogBuilder b = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(deposit == null ? R.string.add_deposit : R.string.edit_deposit)
                .setView(form)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save, null);
        if (deposit != null) b.setNeutralButton(R.string.delete, null);
        AlertDialog dialog = b.show();

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(x -> {
            long paisa = Money.parse(MembersFragment.text(amount));
            if (paisa <= 0) {
                amountBox.setError(getString(R.string.error_amount));
                return;
            }
            String memberId = ids.get(Math.max(0, member.getSelectedItemPosition()));
            store.saveDeposit(deposit == null ? null : deposit.id, memberId, date[0], paisa);
            dialog.dismiss();
            MainActivity a = (MainActivity) requireActivity();
            if (!YearMonth.from(date[0]).equals(a.month())) a.setMonth(YearMonth.from(date[0]));
        });

        if (deposit != null) {
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(x -> {
                dialog.dismiss();
                Ui.confirm(requireContext(), getString(R.string.confirm_delete_deposit),
                        getString(R.string.delete), () -> {
                            store.deleteDeposit(deposit.id);
                        });
            });
        }
    }
}
