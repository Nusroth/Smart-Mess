package com.nusroth.smartmess.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.nusroth.smartmess.R;
import com.nusroth.smartmess.core.Member;
import com.nusroth.smartmess.data.MessStore;

import java.util.ArrayList;
import java.util.List;

/** Everyone in the mess. Only the manager can add, edit or remove people. */
public class MembersFragment extends Fragment implements MainActivity.Refreshable {
    private final MessStore store = MessStore.get();
    private RowAdapter adapter;
    private RecyclerView list;
    private TextView empty, header;
    private ExtendedFloatingActionButton fab;
    private final List<Member> members = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        View v = inflater.inflate(R.layout.fragment_list, container, false);
        list = v.findViewById(R.id.list);
        empty = v.findViewById(R.id.empty);
        header = v.findViewById(R.id.header);
        empty.setText(R.string.members_empty);

        adapter = new RowAdapter(row -> {
            if (!store.isAdmin()) return;
            for (Member m : members) if (m.id.equals(row.id)) edit(m);
        });
        list.setAdapter(adapter);

        fab = v.findViewById(R.id.fab);
        fab.setText(R.string.add_member);
        fab.setOnClickListener(x -> edit(null));
        return v;
    }

    @Override
    public void onResume() {
        super.onResume();
        refresh();
    }

    @Override
    public void refresh() {
        if (!Ui.ready(this)) return;
        boolean admin = store.isAdmin();
        fab.setVisibility(admin ? View.VISIBLE : View.GONE);
        adapter.setClickable(admin);

        members.clear();
        members.addAll(store.data().members());
        int active = 0;
        List<RowAdapter.Row> rows = new ArrayList<>();
        for (Member m : members) {
            if (m.active) active++;
            List<String> sub = new ArrayList<>();
            if (!m.phone.isEmpty()) sub.add(m.phone);
            sub.add(getString(m.hasAccount() ? R.string.uses_app : R.string.no_app));
            rows.add(new RowAdapter.Row(m.id, m.name, String.join(", ", sub),
                    getString(m.active ? R.string.status_active : R.string.status_inactive),
                    m.active ? 0 : requireContext().getColor(R.color.muted)));
        }
        adapter.submit(rows);
        header.setText(admin ? getString(R.string.members_header, active, members.size())
                : getString(R.string.members_header_member, active, members.size()));
        header.setVisibility(members.isEmpty() ? View.GONE : View.VISIBLE);
        Ui.empty(list, empty, members.isEmpty());
    }

    private void edit(@Nullable Member member) {
        View form = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_member, null, false);
        TextInputLayout nameBox = form.findViewById(R.id.name_box);
        TextInputEditText name = form.findViewById(R.id.name);
        TextInputEditText phone = form.findViewById(R.id.phone);
        MaterialSwitch active = form.findViewById(R.id.active);

        if (member != null) {
            name.setText(member.name);
            phone.setText(member.phone);
            active.setChecked(member.active);
        } else {
            active.setVisibility(View.GONE);
        }

        MaterialAlertDialogBuilder b = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(member == null ? R.string.add_member : R.string.edit_member)
                .setView(form)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save, null);
        if (member != null) b.setNeutralButton(R.string.delete, null);
        AlertDialog dialog = b.show();

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(x -> {
            String n = text(name);
            if (n.isEmpty()) {
                nameBox.setError(getString(R.string.error_name));
                return;
            }
            if (member == null) store.addMember(n, text(phone));
            else store.updateMember(member.id, n, text(phone), active.isChecked());
            dialog.dismiss();
        });

        if (member != null) {
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(x -> {
                dialog.dismiss();
                if (member.hasAccount() || store.data().memberHasRecords(member.id)) {
                    new MaterialAlertDialogBuilder(requireContext())
                            .setMessage(getString(member.hasAccount() ? R.string.member_has_account : R.string.member_has_records,
                                    member.name))
                            .setNegativeButton(R.string.cancel, null)
                            .setPositiveButton(R.string.mark_inactive, (d, w) ->
                                    store.updateMember(member.id, member.name, member.phone, false))
                            .show();
                } else {
                    Ui.confirm(requireContext(), getString(R.string.confirm_delete_member, member.name),
                            getString(R.string.delete), () -> store.deleteMember(member.id));
                }
            });
        }
    }

    static String text(TextInputEditText e) {
        return e.getText() == null ? "" : e.getText().toString().trim();
    }
}
