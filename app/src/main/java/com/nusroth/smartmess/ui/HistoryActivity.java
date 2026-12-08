package com.nusroth.smartmess.ui;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.textfield.TextInputEditText;
import com.nusroth.smartmess.R;
import com.nusroth.smartmess.core.MealEntry;
import com.nusroth.smartmess.data.MessStore;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Meal history for a month: search by member name, and optionally pick one day. */
public class HistoryActivity extends AppCompatActivity implements MessStore.Listener {
    static final String EXTRA_MONTH = "month";

    private final MessStore store = MessStore.get();
    private YearMonth month;
    private LocalDate day;
    private TextInputEditText search;
    private Button dayButton;
    private View clearDay;
    private TextView monthTitle, summary, empty;
    private RecyclerView list;
    private final RowAdapter adapter = new RowAdapter(null);

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (store.messId() == null) {
            // Android restarted the app on this screen: open the mess first
            startActivity(new android.content.Intent(this, MainActivity.class));
            finish();
            return;
        }
        setContentView(R.layout.activity_history);
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());
        View appBar = findViewById(R.id.app_bar);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.root), (root, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            appBar.setPadding(bars.left, bars.top, bars.right, 0);
            root.setPadding(0, 0, 0, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        String m = getIntent().getStringExtra(EXTRA_MONTH);
        if (savedInstanceState != null) m = savedInstanceState.getString(EXTRA_MONTH, m);
        month = m == null ? YearMonth.now() : YearMonth.parse(m);

        monthTitle = findViewById(R.id.month_title);
        search = findViewById(R.id.search);
        dayButton = findViewById(R.id.day);
        clearDay = findViewById(R.id.clear_day);
        summary = findViewById(R.id.summary);
        empty = findViewById(R.id.empty);
        list = findViewById(R.id.list);
        list.setAdapter(adapter);

        findViewById(R.id.month_prev).setOnClickListener(v -> setMonth(month.minusMonths(1)));
        findViewById(R.id.month_next).setOnClickListener(v -> setMonth(month.plusMonths(1)));
        dayButton.setOnClickListener(v -> Ui.pickDate(this, day != null ? day : month.atDay(1), d -> {
            day = d;
            month = YearMonth.from(d);
            load();
        }));
        clearDay.setOnClickListener(v -> {
            day = null;
            load();
        });
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) { load(); }
        });
        load();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(EXTRA_MONTH, month.toString());
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (list == null) return;
        store.addListener(this);
        load();
    }

    @Override
    protected void onStop() {
        super.onStop();
        store.removeListener(this);
    }

    @Override
    public void onChanged() { load(); }

    private void setMonth(YearMonth m) {
        month = m;
        day = null;
        load();
    }

    private void load() {
        monthTitle.setText(month.format(MainActivity.MONTH_TITLE));
        dayButton.setText(day == null ? getString(R.string.all_days) : day.format(Ui.DAY));
        clearDay.setVisibility(day == null ? View.GONE : View.VISIBLE);

        String query = search.getText() == null ? "" : search.getText().toString();
        List<MealEntry> found = store.data().history(month, query, day);
        Map<String, String> names = store.data().names();
        int b = 0, l = 0, d = 0;
        List<RowAdapter.Row> rows = new ArrayList<>();
        for (MealEntry e : found) {
            b += e.breakfast;
            l += e.lunch;
            d += e.dinner;
            rows.add(new RowAdapter.Row(e.memberId + e.date, names.getOrDefault(e.memberId, "?"),
                    e.date.format(Ui.DAY_WITH_WEEKDAY) + "\n" + which(e),
                    getResources().getQuantityString(R.plurals.meals_count, e.total(), e.total()), 0));
        }
        adapter.submit(rows);
        summary.setText(getString(R.string.history_summary, b, l, d, b + l + d));
        summary.setVisibility(found.isEmpty() ? View.GONE : View.VISIBLE);
        empty.setText(R.string.history_empty);
        Ui.empty(list, empty, found.isEmpty());
    }

    /** "Breakfast, Lunch" or "Lunch x2, Dinner". */
    private String which(MealEntry e) {
        List<String> parts = new ArrayList<>();
        add(parts, R.string.breakfast, e.breakfast);
        add(parts, R.string.lunch, e.lunch);
        add(parts, R.string.dinner, e.dinner);
        return String.join(", ", parts);
    }

    private void add(List<String> parts, int label, int count) {
        if (count == 1) parts.add(getString(label));
        else if (count > 1) parts.add(getString(R.string.meal_times, getString(label), count));
    }
}
