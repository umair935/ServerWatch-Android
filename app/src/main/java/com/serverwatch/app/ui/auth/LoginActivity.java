package com.serverwatch.app.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;

import androidx.appcompat.app.AppCompatActivity;

import com.serverwatch.app.R;
import com.serverwatch.app.data.AppDatabase;
import com.serverwatch.app.data.User;
import com.serverwatch.app.monitor.WorkScheduler;
import com.serverwatch.app.ui.main.MainActivity;
import com.serverwatch.app.util.AppExecutors;
import com.serverwatch.app.util.PasswordUtils;
import com.serverwatch.app.util.Prefs;
import com.serverwatch.app.util.UiUtils;
import com.serverwatch.app.util.Validator;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.Locale;

public class LoginActivity extends AppCompatActivity {

    private TextInputLayout tilEmail, tilPassword;
    private TextInputEditText etEmail, etPassword;
    private MaterialButton btnLogin;
    private CircularProgressIndicator progress;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);
        UiUtils.applySystemBarPadding(findViewById(R.id.root), true, true);

        tilEmail = findViewById(R.id.tilEmail);
        tilPassword = findViewById(R.id.tilPassword);
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        btnLogin = findViewById(R.id.btnLogin);
        progress = findViewById(R.id.progress);

        btnLogin.setOnClickListener(v -> attemptLogin());
        etPassword.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                attemptLogin();
                return true;
            }
            return false;
        });
        findViewById(R.id.tvGoRegister).setOnClickListener(v ->
                startActivity(new Intent(this, RegisterActivity.class)));
    }

    private void attemptLogin() {
        tilEmail.setError(null);
        tilPassword.setError(null);
        final String email = UiUtils.text(etEmail).toLowerCase(Locale.ROOT);
        final String password = UiUtils.raw(etPassword);

        boolean ok = true;
        if (!Validator.isValidEmail(email)) {
            tilEmail.setError(getString(R.string.err_email));
            ok = false;
        }
        if (password.isEmpty()) {
            tilPassword.setError(getString(R.string.err_password_required));
            ok = false;
        }
        if (!ok) return;

        UiUtils.hideKeyboard(btnLogin);
        setLoading(true);
        AppExecutors.io(() -> {
            User user = AppDatabase.get(this).userDao().findByEmail(email);
            final boolean valid = user != null && PasswordUtils.verify(password, user.salt, user.passwordHash);
            if (valid) {
                Prefs.setUserId(getApplicationContext(), user.id);
            }
            AppExecutors.main(() -> {
                if (isFinishing() || isDestroyed()) return;
                setLoading(false);
                if (valid) {
                    WorkScheduler.schedule(getApplicationContext());
                    Intent i = new Intent(this, MainActivity.class)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(i);
                    finish();
                } else {
                    tilPassword.setError(getString(R.string.err_invalid_login));
                }
            });
        });
    }

    private void setLoading(boolean loading) {
        btnLogin.setEnabled(!loading);
        progress.setVisibility(loading ? View.VISIBLE : View.GONE);
    }
}
