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

import com.google.android.material.chip.Chip;
import com.google.android.material.snackbar.Snackbar;
import com.nusroth.smartmess.R;
import com.nusroth.smartmess.core.MealEntry;
import com.nusroth.smartmess.core.Member;
import com.nusroth.smartmess.core.MessData;
import com.nusroth.smartmess.data.MessStore;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Meals for one day: breakfast, lunch and dinner for each member.
 * The manager can tick anyone; a member can tick only their own row.
 */
public class MealsFragment extends Fragment implements MainActivity.Refreshable {
    private final MessStore store = MessStore.get();
    private LocalDate day;
    private TextView dayTitle, countBreakfast, countLunch, countDinner, countTotal, monthTotal, empty;
    private View copyYesterday;
    private RecyclerView list;
    private final List<Member> members = new ArrayList<>();
    private Map<String, MealEntry> entries = new HashMap<>();
    private final Adapter adapter = new Adapter();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        View v = inflater.inflate(R.layout.fragment_meals, container, false);
        dayTitle = v.findViewById(R.id.day_title);
        countBreakfast = v.findViewById(R.id.count_breakfast);
        countLunch = v.findViewById(R.id.count_lunch);
        countDinner = v.findViewById(R.id.count_dinner);
        countTotal = v.findViewById(R.id.count_total);
        monthTotal = v.findViewById(R.id.month_total);
        empty = v.findViewById(R.id.empty);
        list = v.findViewById(R.id.list);
        list.setAdapter(adapter);
        copyYesterday = v.findViewById(R.id.copy_yesterday);

        v.findViewById(R.id.day_prev).setOnClickListener(x -> setDay(day.minusDays(1)));
        v.findViewById(R.id.day_next).setOnClickListener(x -> setDay(day.plusDays(1)));
        dayTitle.setOnClickListener(x -> Ui.pickDate(requireContext(), day, this::setDay));
        copyYesterday.setOnClickListener(x -> {
            List<MealEntry> copy = store.data().copyFromPreviousDay(day);
            store.setMeals(copy);
            Snackbar.make(v, copy.isEmpty() ? getString(R.string.nothing_to_copy)
                    : getString(R.string.copied_meals, copy.size()), Snackbar.LENGTH_SHORT).show();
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

    /** Runs when the month or the data changes. Keeps the chosen day if it is still in the month. */
    @Override
    public void refresh() {
        if (!Ui.ready(this)) return;
        YearMonth m = month();
        if (day == null || !YearMonth.from(day).equals(m)) {
            LocalDate today = LocalDate.now();
            day = YearMonth.from(today).equals(m) ? today : m.atDay(1);
        }
        load();
    }

    private void setDay(LocalDate d) {
        day = d;
        MainActivity a = (MainActivity) requireActivity();
        if (!YearMonth.from(d).equals(a.month())) {
            a.setMonth(YearMonth.from(d)); // it calls refresh(), which keeps this day
            return;
        }
        load();
    }

    private void load() {
        MessData data = store.data();
        entries = data.mealsOn(day);
        members.clear();
        // active members, plus anyone who already has meals on this day
        for (Member m : data.members()) {
            if (m.active || entries.containsKey(m.id)) members.add(m);
        }
        // a member sees their own row first
        for (int i = 0; i < members.size(); i++) {
            if (!store.isAdmin() && store.canEditMeals(members.get(i))) {
                members.add(0, members.remove(i));
                break;
            }
        }
        dayTitle.setText(day.format(Ui.DAY_WITH_WEEKDAY));
        copyYesterday.setVisibility(store.isAdmin() ? View.VISIBLE : View.GONE);
        adapter.notifyDataSetChanged();

        int[] c = data.dayCounts(day);
        countBreakfast.setText(String.valueOf(c[0]));
        countLunch.setText(String.valueOf(c[1]));
        countDinner.setText(String.valueOf(c[2]));
        countTotal.setText(String.valueOf(c[3]));
        double monthSum = 0;
        for (double x : data.mealTotals(month()).values()) monthSum += x;
        monthTotal.setText(getString(R.string.month_total_meals, (int) monthSum));

        empty.setText(R.string.meals_empty);
        Ui.empty(list, empty, members.isEmpty());
    }

    private String meals(int n) {
        return getResources().getQuantityString(R.plurals.meals_count, n, n);
    }

    /** meal: 0 breakfast, 1 lunch, 2 dinner. */
    private void toggle(Member m, int meal, boolean on) {
        MealEntry old = entries.get(m.id);
        int b = old == null ? 0 : old.breakfast;
        int l = old == null ? 0 : old.lunch;
        int d = old == null ? 0 : old.dinner;
        int value = on ? 1 : 0;
        if (meal == 0) b = value; else if (meal == 1) l = value; else d = value;
        MealEntry next = new MealEntry(m.id, day, b, l, d);
        if (next.isEmpty()) entries.remove(m.id); else entries.put(m.id, next);
        store.setMeals(next);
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
            MealEntry e = entries.get(m.id);
            boolean editable = store.canEditMeals(m);
            h.name.setText(m.name);
            h.total.setText(meals(e == null ? 0 : e.total()));
            bind(h.breakfast, m, 0, e == null ? 0 : e.breakfast, R.string.breakfast, editable, h);
            bind(h.lunch, m, 1, e == null ? 0 : e.lunch, R.string.lunch, editable, h);
            bind(h.dinner, m, 2, e == null ? 0 : e.dinner, R.string.dinner, editable, h);
        }

        private void bind(Chip chip, Member m, int meal, int count, int label, boolean editable, Holder h) {
            chip.setOnCheckedChangeListener(null);
            chip.setChecked(count > 0);
            chip.setText(count > 1 ? getString(R.string.meal_times, getString(label), count) : getString(label));
            chip.setEnabled(editable);
            chip.setOnCheckedChangeListener((button, checked) -> {
                toggle(m, meal, checked);
                MealEntry now = entries.get(m.id);
                h.total.setText(meals(now == null ? 0 : now.total()));
            });
        }

        @Override
        public int getItemCount() { return members.size(); }
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final TextView name, total;
        final Chip breakfast, lunch, dinner;

        Holder(View v) {
            super(v);
            name = v.findViewById(R.id.meal_name);
            total = v.findViewById(R.id.meal_total);
            breakfast = v.findViewById(R.id.chip_breakfast);
            lunch = v.findViewById(R.id.chip_lunch);
            dinner = v.findViewById(R.id.chip_dinner);
        }
    }
}
