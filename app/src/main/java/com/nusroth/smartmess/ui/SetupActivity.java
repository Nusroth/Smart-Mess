package com.nusroth.smartmess.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputLayout;
import com.nusroth.smartmess.R;
import com.nusroth.smartmess.data.Accounts;

/** After sign-in, an account with no mess either starts one (becomes manager) or joins one with a code. */
public class SetupActivity extends AppCompatActivity {
    private Accounts.Profile me;
    private View progress, create, join;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_setup);
        progress = findViewById(R.id.progress);
        create = findViewById(R.id.create);
        join = findViewById(R.id.join);
        create.setOnClickListener(v -> createMess());
        join.setOnClickListener(v -> joinMess());
        findViewById(R.id.sign_out).setOnClickListener(v -> {
            Accounts.signOut();
            startActivity(new Intent(this, LoginActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            finish();
        });

        busy(true);
        Accounts.loadProfile(new Accounts.Result<Accounts.Profile>() {
            @Override
            public void ok(Accounts.Profile p) {
                me = p;
                busy(false);
                ((TextView) findViewById(R.id.hello)).setText(getString(R.string.setup_hello,
                        p.name.isEmpty() ? p.email : p.name));
            }

            @Override
            public void failed(Exception e) {
                busy(false);
                show(getString(R.string.error_network, e.getLocalizedMessage()));
            }
        });
    }

    private void busy(boolean on) {
        progress.setVisibility(on ? View.VISIBLE : View.GONE);
        create.setEnabled(!on);
        join.setEnabled(!on);
    }

    private void createMess() {
        if (me == null) return;
        TextInputLayout box = findViewById(R.id.mess_name_box);
        box.setError(null);
        String name = LoginActivity.text(findViewById(R.id.mess_name));
        if (name.isEmpty()) {
            box.setError(getString(R.string.error_mess_name));
            return;
        }
        busy(true);
        Accounts.createMess(me, name, done());
    }

    private void joinMess() {
        if (me == null) return;
        TextInputLayout box = findViewById(R.id.code_box);
        box.setError(null);
        String code = LoginActivity.text(findViewById(R.id.code));
        busy(true);
        Accounts.joinMess(me, code, new Accounts.Result<String>() {
            @Override
            public void ok(String value) { openApp(); }

            @Override
            public void failed(Exception e) {
                busy(false);
                if (e instanceof IllegalArgumentException) box.setError(getString(R.string.error_code));
                else show(getString(R.string.error_network, e.getLocalizedMessage()));
            }
        });
    }

    private Accounts.Result<String> done() {
        return new Accounts.Result<String>() {
            @Override
            public void ok(String code) { openApp(); }

            @Override
            public void failed(Exception e) {
                busy(false);
                show(getString(R.string.error_network, e.getLocalizedMessage()));
            }
        };
    }

    private void openApp() {
        startActivity(new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        finish();
    }

    private void show(String message) {
        Snackbar.make(findViewById(android.R.id.content), message, Snackbar.LENGTH_LONG).show();
    }
}
