package com.nusroth.smartmess.ui;

import android.content.Intent;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.util.Patterns;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.GetCredentialCancellationException;
import androidx.credentials.exceptions.GetCredentialException;

import com.google.android.libraries.identity.googleid.GetGoogleIdOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.auth.GoogleAuthProvider;
import com.nusroth.smartmess.R;

/** Sign in with email and password, or with a Google account. */
public class LoginActivity extends AppCompatActivity {
    private TextInputLayout emailBox, passwordBox;
    private TextInputEditText email, password;
    private View progress, signIn, google;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);
        emailBox = findViewById(R.id.email_box);
        passwordBox = findViewById(R.id.password_box);
        email = findViewById(R.id.email);
        password = findViewById(R.id.password);
        progress = findViewById(R.id.progress);
        signIn = findViewById(R.id.sign_in);
        google = findViewById(R.id.google);

        signIn.setOnClickListener(v -> signInWithEmail());
        google.setOnClickListener(v -> signInWithGoogle());
        findViewById(R.id.forgot).setOnClickListener(v -> resetPassword());
        findViewById(R.id.create_account).setOnClickListener(v ->
                startActivity(new Intent(this, SignUpActivity.class)));
    }

    static String text(TextInputEditText e) {
        return e.getText() == null ? "" : e.getText().toString().trim();
    }

    private void busy(boolean on) {
        progress.setVisibility(on ? View.VISIBLE : View.GONE);
        signIn.setEnabled(!on);
        google.setEnabled(!on);
    }

    private void signInWithEmail() {
        emailBox.setError(null);
        passwordBox.setError(null);
        String e = text(email).toLowerCase(java.util.Locale.ROOT);
        String p = password.getText() == null ? "" : password.getText().toString();
        if (!Patterns.EMAIL_ADDRESS.matcher(e).matches()) {
            emailBox.setError(getString(R.string.error_email));
            return;
        }
        if (p.isEmpty()) {
            passwordBox.setError(getString(R.string.error_password_empty));
            return;
        }
        busy(true);
        FirebaseAuth.getInstance().signInWithEmailAndPassword(e, p)
                .addOnSuccessListener(r -> openApp())
                .addOnFailureListener(ex -> {
                    busy(false);
                    if (ex instanceof FirebaseAuthInvalidUserException
                            || ex instanceof FirebaseAuthInvalidCredentialsException) {
                        passwordBox.setError(getString(R.string.error_wrong_login));
                    } else {
                        show(getString(R.string.error_network, ex.getLocalizedMessage()));
                    }
                });
    }

    private void resetPassword() {
        String e = text(email).toLowerCase(java.util.Locale.ROOT);
        if (!Patterns.EMAIL_ADDRESS.matcher(e).matches()) {
            emailBox.setError(getString(R.string.error_email_for_reset));
            return;
        }
        FirebaseAuth.getInstance().sendPasswordResetEmail(e)
                .addOnSuccessListener(v -> show(getString(R.string.reset_sent, e)))
                .addOnFailureListener(ex -> show(getString(R.string.error_network, ex.getLocalizedMessage())));
    }

    private void signInWithGoogle() {
        GetGoogleIdOption option = new GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(getString(R.string.default_web_client_id))
                .build();
        GetCredentialRequest request = new GetCredentialRequest.Builder()
                .addCredentialOption(option)
                .build();
        busy(true);
        CredentialManager.create(this).getCredentialAsync(this, request, new CancellationSignal(),
                ContextCompat.getMainExecutor(this),
                new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                    @Override
                    public void onResult(GetCredentialResponse response) {
                        Credential c = response.getCredential();
                        if (c instanceof CustomCredential
                                && GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL.equals(c.getType())) {
                            GoogleIdTokenCredential g = GoogleIdTokenCredential.createFrom(c.getData());
                            FirebaseAuth.getInstance()
                                    .signInWithCredential(GoogleAuthProvider.getCredential(g.getIdToken(), null))
                                    .addOnSuccessListener(r -> openApp())
                                    .addOnFailureListener(ex -> {
                                        busy(false);
                                        show(getString(R.string.error_google, ex.getLocalizedMessage()));
                                    });
                        } else {
                            busy(false);
                            show(getString(R.string.error_google, c.getType()));
                        }
                    }

                    @Override
                    public void onError(GetCredentialException e) {
                        busy(false);
                        if (!(e instanceof GetCredentialCancellationException)) {
                            show(getString(R.string.error_google, e.getLocalizedMessage()));
                        }
                    }
                });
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
