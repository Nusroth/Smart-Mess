package com.nusroth.smartmess.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.snackbar.Snackbar;
import com.nusroth.smartmess.R;
import com.nusroth.smartmess.core.Member;
import com.nusroth.smartmess.core.Money;
import com.nusroth.smartmess.data.MessRepository;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Meals for one day: each member gets a - / + stepper in half-meal steps. */
public class MealsFragment extends Fragment implements MainActivity.Refreshable {
    private static final double STEP = 0.5;
    private static final double MAX = 10;

    private MessRepository repo;
    private LocalDate day;
    private TextView dayTitle, dayTotal, monthTotal, empty;
    private RecyclerView list;
    private final List<Member> members = new ArrayList<>();
    private Map<Long, Double> counts;
    private final Adapter adapter = new Adapter();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        View v = inflater.inflate(R.layout.fragment_meals, container, false);
        repo = MessRepository.get(requireContext());
        dayTitle = v.findViewById(R.id.day_title);
        dayTotal = v.findViewById(R.id.day_total);
        monthTotal = v.findViewById(R.id.month_total);
        empty = v.findViewById(R.id.empty);
        list = v.findViewById(R.id.list);
        list.setAdapter(adapter);

        v.findViewById(R.id.day_prev).setOnClickListener(x -> setDay(day.minusDays(1)));
        v.findViewById(R.id.day_next).setOnClickListener(x -> setDay(day.plusDays(1)));
        dayTitle.setOnClickListener(x -> Ui.pickDate(requireContext(), day, this::setDay));
        v.findViewById(R.id.copy_yesterday).setOnClickListener(x -> {
            int n = repo.copyPreviousDay(day);
            load();
            Snackbar.make(v, n == 0 ? getString(R.string.nothing_to_copy) : getString(R.string.copied_meals, n),
                    Snackbar.LENGTH_SHORT).show();
        });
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

    /** Called when the month changes: jump to today if it is in that month, else the 1st. */
    @Override
    public void refresh() {
        YearMonth m = month();
        if (day == null || !YearMonth.from(day).equals(m)) {
            LocalDate today = LocalDate.now();
            day = YearMonth.from(today).equals(m) ? today : m.atDay(1);
        }
        load();
    }

    private void setDay(LocalDate d) {
        day = d;
        YearMonth m = YearMonth.from(d);
        MainActivity a = (MainActivity) requireActivity();
        if (!m.equals(a.month())) {
            a.setMonth(m); // keeps the month bar in step; it calls refresh(), which keeps this day
            return;
        }
        load();
    }

    private void load() {
        counts = repo.mealsOn(day);
        members.clear();
        // active members, plus inactive ones who already have meals on this day
        for (Member m : repo.members()) {
            if (m.active || counts.containsKey(m.id)) members.add(m);
        }
        dayTitle.setText(day.format(Ui.DAY_WITH_WEEKDAY));
        adapter.notifyDataSetChanged();
        updateTotals();
        empty.setText(R.string.meals_empty);
        Ui.empty(list, empty, members.isEmpty());
    }

    private void updateTotals() {
        double sum = 0;
        for (double c : counts.values()) sum += c;
        dayTotal.setText(getString(R.string.day_total, Money.meals(sum)));
        double monthSum = 0;
        for (double c : repo.mealTotals(month()).values()) monthSum += c;
        monthTotal.setText(getString(R.string.month_total_meals, Money.meals(monthSum)));
    }

    private void change(Member m, double delta) {
        double now = counts.getOrDefault(m.id, 0.0);
        double next = Math.max(0, Math.min(MAX, now + delta));
        if (next == now) return;
        repo.setMeals(m.id, day, next);
        if (next == 0) counts.remove(m.id); else counts.put(m.id, next);
        adapter.notifyItemChanged(members.indexOf(m));
        updateTotals();
    }

    private final class Adapter extends RecyclerView.Adapter<Holder> {
        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_meal, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull Holder h, int position) {
            Member m = members.get(position);
            double c = counts == null ? 0 : counts.getOrDefault(m.id, 0.0);
            h.name.setText(m.name);
            h.count.setText(Money.meals(c));
            h.count.setAlpha(c == 0 ? 0.4f : 1f);
            h.minus.setEnabled(c > 0);
            h.minus.setOnClickListener(x -> change(m, -STEP));
            h.plus.setOnClickListener(x -> change(m, STEP));
            h.plusOne.setOnClickListener(x -> change(m, 1));
        }

        @Override
        public int getItemCount() { return members.size(); }
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final TextView name, count;
        final View minus, plus, plusOne;

        Holder(View v) {
            super(v);
            name = v.findViewById(R.id.meal_name);
            count = v.findViewById(R.id.meal_count);
            minus = v.findViewById(R.id.meal_minus);
            plus = v.findViewById(R.id.meal_plus);
            plusOne = v.findViewById(R.id.meal_plus_one);
        }
    }
}
