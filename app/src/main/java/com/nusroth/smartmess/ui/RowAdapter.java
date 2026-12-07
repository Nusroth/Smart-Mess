package com.nusroth.smartmess.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.nusroth.smartmess.R;

import java.util.ArrayList;
import java.util.List;

/** A list of simple rows: title, a line under it, and an amount on the right. */
final class RowAdapter extends RecyclerView.Adapter<RowAdapter.Holder> {

    static final class Row {
        final String id;
        final String title;
        final String subtitle;
        final String amount;
        final int amountColor; // 0 = default text color

        Row(String id, String title, String subtitle, String amount, int amountColor) {
            this.id = id;
            this.title = title;
            this.subtitle = subtitle;
            this.amount = amount;
            this.amountColor = amountColor;
        }
    }

    interface OnRowClick {
        void onClick(Row row);
    }

    private final List<Row> rows = new ArrayList<>();
    private final OnRowClick onClick;
    private boolean clickable = true;

    RowAdapter(OnRowClick onClick) {
        this.onClick = onClick;
    }

    /** Rows open on tap only when the user may edit them. */
    void setClickable(boolean on) {
        clickable = on;
    }

    void submit(List<Row> newRows) {
        rows.clear();
        rows.addAll(newRows);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_row, parent, false);
        return new Holder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        Row r = rows.get(position);
        h.title.setText(r.title);
        h.subtitle.setText(r.subtitle);
        h.subtitle.setVisibility(r.subtitle == null || r.subtitle.isEmpty() ? View.GONE : View.VISIBLE);
        h.amount.setText(r.amount);
        if (r.amountColor != 0) h.amount.setTextColor(r.amountColor);
        else h.amount.setTextColor(h.defaultAmountColor);
        boolean tappable = onClick != null && clickable;
        h.itemView.setOnClickListener(tappable ? v -> onClick.onClick(r) : null);
        h.itemView.setClickable(tappable);
    }

    @Override
    public int getItemCount() { return rows.size(); }

    static final class Holder extends RecyclerView.ViewHolder {
        final TextView title, subtitle, amount;
        final int defaultAmountColor;

        Holder(View v) {
            super(v);
            title = v.findViewById(R.id.row_title);
            subtitle = v.findViewById(R.id.row_subtitle);
            amount = v.findViewById(R.id.row_amount);
            defaultAmountColor = amount.getCurrentTextColor();
        }
    }
}
