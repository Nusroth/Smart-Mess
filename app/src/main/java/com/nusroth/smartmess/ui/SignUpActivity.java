package com.nusroth.smartmess.ui;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseAuthWeakPasswordException;
import com.nusroth.smartmess.R;
import com.nusroth.smartmess.data.Accounts;

import java.util.Locale;

/** New account with email and password. Name and phone go into the user's profile. */
public class SignUpActivity extends AppCompatActivity {
    static final int MIN_PASSWORD = 6;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_sign_up);
        findViewById(R.id.sign_up).setOnClickListener(v -> signUp());
        findViewById(R.id.have_account).setOnClickListener(v -> finish());
    }

    private void signUp() {
        TextInputLayout nameBox = findViewById(R.id.name_box);
        TextInputLayout emailBox = findViewById(R.id.email_box);
        TextInputLayout passwordBox = findViewById(R.id.password_box);
        TextInputLayout confirmBox = findViewById(R.id.confirm_box);
        nameBox.setError(null);
        emailBox.setError(null);
        passwordBox.setError(null);
        confirmBox.setError(null);

        String name = LoginActivity.text(findViewById(R.id.name));
        String phone = LoginActivity.text(findViewById(R.id.phone));
        String email = LoginActivity.text(findViewById(R.id.email)).toLowerCase(Locale.ROOT);
        TextInputEditText passwordField = findViewById(R.id.password);
        TextInputEditText confirmField = findViewById(R.id.confirm);
        String password = passwordField.getText() == null ? "" : passwordField.getText().toString();
        String confirm = confirmField.getText() == null ? "" : confirmField.getText().toString();

        if (name.isEmpty()) { nameBox.setError(getString(R.string.error_name)); return; }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) { emailBox.setError(getString(R.string.error_email)); return; }
        if (password.length() < MIN_PASSWORD) { passwordBox.setError(getString(R.string.error_password_short, MIN_PASSWORD)); return; }
        if (!password.equals(confirm)) { confirmBox.setError(getString(R.string.error_password_match)); return; }

        View button = findViewById(R.id.sign_up);
        View progress = findViewById(R.id.progress);
        button.setEnabled(false);
        progress.setVisibility(View.VISIBLE);
        FirebaseAuth.getInstance().createUserWithEmailAndPassword(email, password)
                .addOnSuccessListener(r -> Accounts.saveProfile(name, phone,
                        v -> {
                            startActivity(new Intent(this, MainActivity.class)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
                            finish();
                        },
                        ex -> {
                            button.setEnabled(true);
                            progress.setVisibility(View.GONE);
                            show(getString(R.string.error_network, ex.getLocalizedMessage()));
                        }))
                .addOnFailureListener(ex -> {
                    button.setEnabled(true);
                    progress.setVisibility(View.GONE);
                    if (ex instanceof FirebaseAuthUserCollisionException) emailBox.setError(getString(R.string.error_email_taken));
                    else if (ex instanceof FirebaseAuthWeakPasswordException) passwordBox.setError(getString(R.string.error_password_short, MIN_PASSWORD));
                    else show(getString(R.string.error_network, ex.getLocalizedMessage()));
                });
    }

    private void show(String message) {
        Snackbar.make(findViewById(android.R.id.content), message, Snackbar.LENGTH_LONG).show();
    }
}
