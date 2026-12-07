package com.nusroth.smartmess.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.nusroth.smartmess.R;
import com.nusroth.smartmess.data.Accounts;
import com.nusroth.smartmess.data.MessStore;

import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** One screen with a month switcher on top and five tabs at the bottom. */
public class MainActivity extends AppCompatActivity implements MessStore.Listener {
    private static final String KEY_MONTH = "month";
    static final DateTimeFormatter MONTH_TITLE = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);

    private YearMonth month = YearMonth.now();
    private TextView monthTitle;
    private View loading;
    private BottomNavigationView nav;
    private MessStore store;
    private boolean ready;
    private Bundle restoredState;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (Accounts.currentUser() == null) {
            go(LoginActivity.class);
            return;
        }
        setContentView(R.layout.activity_main);
        setSupportActionBar(findViewById(R.id.toolbar));
        fitSystemBars();
        restoredState = savedInstanceState;
        if (savedInstanceState != null) month = YearMonth.parse(savedInstanceState.getString(KEY_MONTH, month.toString()));

        store = MessStore.get();
        loading = findViewById(R.id.loading);
        monthTitle = findViewById(R.id.month_title);
        findViewById(R.id.month_prev).setOnClickListener(v -> setMonth(month.minusMonths(1)));
        findViewById(R.id.month_next).setOnClickListener(v -> setMonth(month.plusMonths(1)));
        monthTitle.setOnClickListener(v -> setMonth(YearMonth.now()));
        showMonth();

        nav = findViewById(R.id.bottom_nav);
        nav.setOnItemSelectedListener(item -> {
            show(item.getItemId());
            return true;
        });

        loading.setVisibility(View.VISIBLE);
        Accounts.loadProfile(new Accounts.Result<Accounts.Profile>() {
            @Override
            public void ok(Accounts.Profile p) {
                if (isFinishing() || isDestroyed()) return;
                if (!p.hasMess()) {
                    go(SetupActivity.class);
                    return;
                }
                store.open(p.messId, p.uid, p.isAdmin());
                ready = true;
                loading.setVisibility(View.GONE);
                invalidateOptionsMenu();
                onChanged();
                if (restoredState == null) nav.setSelectedItemId(R.id.tab_dashboard);
                else refreshCurrent();
            }

            @Override
            public void failed(Exception e) {
                if (isFinishing() || isDestroyed()) return;
                loading.setVisibility(View.GONE);
                Snackbar.make(findViewById(R.id.container), getString(R.string.error_network, e.getLocalizedMessage()),
                        Snackbar.LENGTH_INDEFINITE).setAction(R.string.retry, v -> recreate()).show();
            }
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (store == null) return;
        store.addListener(this);
        store.setErrorListener(this::showError);
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (store == null) return;
        store.removeListener(this);
        store.setErrorListener(null);
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(KEY_MONTH, month.toString());
    }

    /** Called by the store whenever anything in the mess changes (here or on another phone). */
    @Override
    public void onChanged() {
        if (!ready) return;
        String name = store.messName();
        if (getSupportActionBar() != null) getSupportActionBar().setTitle(name.isEmpty() ? getString(R.string.app_name) : name);
        refreshCurrent();
    }

    private void showError(Exception e) {
        boolean denied = e instanceof FirebaseFirestoreException
                && ((FirebaseFirestoreException) e).getCode() == FirebaseFirestoreException.Code.PERMISSION_DENIED;
        String msg = denied ? getString(R.string.error_not_allowed) : getString(R.string.error_network, e.getLocalizedMessage());
        Snackbar.make(findViewById(R.id.container), msg, Snackbar.LENGTH_LONG).show();
    }

    // ---------- menu ----------

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.main_menu, menu);
        return true;
    }

    @Override
    public boolean onPrepareOptionsMenu(Menu menu) {
        menu.findItem(R.id.action_history).setVisible(ready);
        menu.findItem(R.id.action_code).setVisible(ready);
        menu.findItem(R.id.action_leave).setVisible(ready && !store.isAdmin());
        return super.onPrepareOptionsMenu(menu);
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.action_history) {
            startActivity(new Intent(this, HistoryActivity.class).putExtra(HistoryActivity.EXTRA_MONTH, month.toString()));
            return true;
        } else if (id == R.id.action_code) {
            showCode();
            return true;
        } else if (id == R.id.action_leave) {
            new MaterialAlertDialogBuilder(this)
                    .setMessage(getString(R.string.confirm_leave, store.messName()))
                    .setNegativeButton(R.string.cancel, null)
                    .setPositiveButton(R.string.leave, (d, w) -> Accounts.leaveMess(v -> {
                        store.close();
                        go(SetupActivity.class);
                    }, this::showError))
                    .show();
            return true;
        } else if (id == R.id.action_sign_out) {
            new MaterialAlertDialogBuilder(this)
                    .setMessage(R.string.confirm_sign_out)
                    .setNegativeButton(R.string.cancel, null)
                    .setPositiveButton(R.string.sign_out, (d, w) -> {
                        Accounts.signOut();
                        go(LoginActivity.class);
                    })
                    .show();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void showCode() {
        String code = store.messId();
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.mess_code_title)
                .setMessage(getString(R.string.mess_code_message, code))
                .setNegativeButton(R.string.close, null)
                .setPositiveButton(R.string.share, (d, w) -> startActivity(Intent.createChooser(
                        new Intent(Intent.ACTION_SEND).setType("text/plain")
                                .putExtra(Intent.EXTRA_TEXT, getString(R.string.mess_code_share, store.messName(), code)),
                        getString(R.string.share))))
                .show();
    }

    private void go(Class<?> screen) {
        startActivity(new Intent(this, screen).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        finish();
    }

    // ---------- layout ----------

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
        if (!ready) return;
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
        if (!ready) return;
        Fragment f = getSupportFragmentManager().findFragmentById(R.id.container);
        if (f instanceof Refreshable && f.isAdded() && f.getView() != null) ((Refreshable) f).refresh();
    }

    public boolean isReady() { return ready; }

    public interface Refreshable {
        void refresh();
    }
}
