package com.nusroth.smartmess.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.nusroth.smartmess.R;

import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** One screen with a month switcher on top and five tabs at the bottom. */
public class MainActivity extends AppCompatActivity {
    private static final String KEY_MONTH = "month";
    private static final DateTimeFormatter MONTH_TITLE = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);

    private YearMonth month = YearMonth.now();
    private TextView monthTitle;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        setSupportActionBar(findViewById(R.id.toolbar));
        fitSystemBars();

        if (savedInstanceState != null) month = YearMonth.parse(savedInstanceState.getString(KEY_MONTH, month.toString()));

        monthTitle = findViewById(R.id.month_title);
        findViewById(R.id.month_prev).setOnClickListener(v -> setMonth(month.minusMonths(1)));
        findViewById(R.id.month_next).setOnClickListener(v -> setMonth(month.plusMonths(1)));
        monthTitle.setOnClickListener(v -> setMonth(YearMonth.now()));
        showMonth();

        BottomNavigationView nav = findViewById(R.id.bottom_nav);
        nav.setOnItemSelectedListener(item -> {
            show(item.getItemId());
            return true;
        });
        if (savedInstanceState == null) nav.setSelectedItemId(R.id.tab_dashboard);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(KEY_MONTH, month.toString());
    }

    /**
     * On Android 15+ the app draws behind the status and navigation bars. Push the teal bar
     * below the status bar (its color still fills behind it) and keep the tabs above the navigation bar.
     */
    private void fitSystemBars() {
        View appBar = findViewById(R.id.app_bar);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.root), (root, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            appBar.setPadding(bars.left, bars.top, bars.right, 0);
            root.setPadding(0, 0, 0, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });
    }

    public YearMonth month() { return month; }

    public void setMonth(YearMonth m) {
        month = m;
        showMonth();
        refreshCurrent();
    }

    private void showMonth() {
        monthTitle.setText(month.format(MONTH_TITLE));
    }

    private void show(int tabId) {
        Fragment f;
        if (tabId == R.id.tab_meals) f = new MealsFragment();
        else if (tabId == R.id.tab_expenses) f = new ExpensesFragment();
        else if (tabId == R.id.tab_deposits) f = new DepositsFragment();
        else if (tabId == R.id.tab_members) f = new MembersFragment();
        else f = new DashboardFragment();
        getSupportFragmentManager().beginTransaction().replace(R.id.container, f).commit();
    }

    /** Tells the visible tab to reload, e.g. after the month changes. */
    public void refreshCurrent() {
        Fragment f = getSupportFragmentManager().findFragmentById(R.id.container);
        if (f instanceof Refreshable && f.isAdded()) ((Refreshable) f).refresh();
    }

    public interface Refreshable {
        void refresh();
    }
}
