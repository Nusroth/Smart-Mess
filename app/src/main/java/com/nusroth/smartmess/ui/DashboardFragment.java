package com.nusroth.smartmess.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.nusroth.smartmess.R;
import com.nusroth.smartmess.core.Money;
import com.nusroth.smartmess.core.MonthReport;
import com.nusroth.smartmess.data.MessRepository;

import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;

/** The month at a glance: meal rate, totals, each member's balance and who pays whom. */
public class DashboardFragment extends Fragment implements MainActivity.Refreshable {
    private MessRepository repo;
    private View content, empty;
    private TextView rate, meals, bazar, bills, deposits, cash, cashLabel;
    private LinearLayout balances, settle;
    private TextView settleEmpty;
    private MonthReport report;
    private Map<Long, String> names;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        View v = inflater.inflate(R.layout.fragment_dashboard, container, false);
        repo = MessRepository.get(requireContext());
        content = v.findViewById(R.id.content);
        empty = v.findViewById(R.id.empty);
        rate = v.findViewById(R.id.stat_rate);
        meals = v.findViewById(R.id.stat_meals);
        bazar = v.findViewById(R.id.stat_bazar);
        bills = v.findViewById(R.id.stat_bills);
        deposits = v.findViewById(R.id.stat_deposits);
        cash = v.findViewById(R.id.stat_cash);
        cashLabel = v.findViewById(R.id.stat_cash_label);
        balances = v.findViewById(R.id.balances);
        settle = v.findViewById(R.id.settle);
        settleEmpty = v.findViewById(R.id.settle_empty);
        v.findViewById(R.id.share).setOnClickListener(x -> share());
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
        report = repo.report(month());
        names = Ui.names(repo.members());

        boolean nothing = report.lines.isEmpty() && report.bazarTotal == 0 && report.billTotal == 0
                && report.depositTotal == 0;
        content.setVisibility(nothing ? View.GONE : View.VISIBLE);
        empty.setVisibility(nothing ? View.VISIBLE : View.GONE);
        if (nothing) return;

        rate.setText(Money.rate(report.mealRate));
        meals.setText(Money.meals(report.totalMeals));
        bazar.setText(Money.format(report.bazarTotal));
        bills.setText(Money.format(report.billTotal));
        deposits.setText(Money.format(report.depositTotal));
        cash.setText(Money.format(Math.abs(report.fundBalance)));
        cashLabel.setText(report.fundBalance >= 0 ? R.string.stat_cash : R.string.stat_fund_short);
        cash.setTextColor(requireContext().getColor(report.fundBalance >= 0 ? R.color.positive : R.color.negative));

        LayoutInflater inflater = LayoutInflater.from(requireContext());
        balances.removeAllViews();
        for (MonthReport.Line l : report.lines) {
            View row = inflater.inflate(R.layout.item_balance, balances, false);
            ((TextView) row.findViewById(R.id.bal_name)).setText(l.member.name);
            ((TextView) row.findViewById(R.id.bal_detail)).setText(getString(R.string.balance_detail,
                    Money.meals(l.meals), Money.format(l.mealCost), Money.format(l.billShare), Money.format(l.totalPaid())));
            TextView amount = row.findViewById(R.id.bal_amount);
            TextView label = row.findViewById(R.id.bal_label);
            if (l.balance > 0) {
                amount.setText(Money.format(l.balance));
                label.setText(R.string.gets_back);
                amount.setTextColor(requireContext().getColor(R.color.positive));
            } else if (l.balance < 0) {
                amount.setText(Money.format(-l.balance));
                label.setText(R.string.owes);
                amount.setTextColor(requireContext().getColor(R.color.negative));
            } else {
                amount.setText(Money.format(0));
                label.setText(R.string.settled);
                amount.setTextColor(requireContext().getColor(R.color.muted));
            }
            balances.addView(row);
        }

        settle.removeAllViews();
        for (MonthReport.Transfer t : report.transfers) {
            View row = inflater.inflate(R.layout.item_transfer, settle, false);
            ((TextView) row.findViewById(R.id.tr_text)).setText(transferText(t));
            ((TextView) row.findViewById(R.id.tr_amount)).setText(Money.format(t.amount));
            settle.addView(row);
        }
        settleEmpty.setVisibility(report.transfers.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private String who(Long id) {
        return id == null ? getString(R.string.manager) : names.getOrDefault(id, "?");
    }

    private String transferText(MonthReport.Transfer t) {
        return getString(R.string.transfer_line, who(t.fromId), who(t.toId));
    }

    private void share() {
        if (report == null) return;
        String title = month().format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH));
        StringBuilder s = new StringBuilder();
        s.append(getString(R.string.share_title, title)).append("\n\n");
        s.append(getString(R.string.share_totals, Money.meals(report.totalMeals), Money.format(report.bazarTotal),
                Money.rate(report.mealRate), Money.format(report.billTotal), Money.format(report.depositTotal))).append("\n\n");
        for (MonthReport.Line l : report.lines) {
            String state = l.balance > 0 ? getString(R.string.share_gets, Money.format(l.balance))
                    : l.balance < 0 ? getString(R.string.share_owes, Money.format(-l.balance))
                    : getString(R.string.settled);
            s.append(getString(R.string.share_member, l.member.name, Money.meals(l.meals),
                    Money.format(l.totalCost()), Money.format(l.totalPaid()), state)).append('\n');
        }
        if (!report.transfers.isEmpty()) {
            s.append('\n').append(getString(R.string.settle_title)).append('\n');
            for (MonthReport.Transfer t : report.transfers) {
                s.append("- ").append(transferText(t)).append(": ").append(Money.format(t.amount)).append('\n');
            }
        }
        Intent send = new Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_SUBJECT, getString(R.string.share_title, title))
                .putExtra(Intent.EXTRA_TEXT, s.toString().trim());
        startActivity(Intent.createChooser(send, getString(R.string.share)));
    }
}
