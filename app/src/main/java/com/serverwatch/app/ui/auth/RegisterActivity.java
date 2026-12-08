package com.serverwatch.app.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.serverwatch.app.R;
import com.serverwatch.app.data.AppDatabase;
import com.serverwatch.app.data.User;
import com.serverwatch.app.ui.main.MainActivity;
import com.serverwatch.app.ui.profile.PrivacyPolicyActivity;
import com.serverwatch.app.util.AppExecutors;
import com.serverwatch.app.util.PasswordUtils;
import com.serverwatch.app.util.Prefs;
import com.serverwatch.app.util.UiUtils;
import com.serverwatch.app.util.Validator;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.Locale;

public class RegisterActivity extends AppCompatActivity {

    private TextInputLayout tilName, tilEmail, tilPassword, tilConfirm;
    private TextInputEditText etName, etEmail, etPassword, etConfirm;
    private MaterialCheckBox cbTerms;
    private MaterialButton btnRegister;
    private CircularProgressIndicator progress;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);
        UiUtils.applySystemBarPadding(findViewById(R.id.root), true, true);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        tilName = findViewById(R.id.tilName);
        tilEmail = findViewById(R.id.tilEmail);
        tilPassword = findViewById(R.id.tilPassword);
        tilConfirm = findViewById(R.id.tilConfirm);
        etName = findViewById(R.id.etName);
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        etConfirm = findViewById(R.id.etConfirm);
        cbTerms = findViewById(R.id.cbTerms);
        btnRegister = findViewById(R.id.btnRegister);
        progress = findViewById(R.id.progress);

        findViewById(R.id.tvPrivacy).setOnClickListener(v ->
                startActivity(new Intent(this, PrivacyPolicyActivity.class)));
        findViewById(R.id.tvGoLogin).setOnClickListener(v -> finish());
        btnRegister.setOnClickListener(v -> attemptRegister());
    }

    private void attemptRegister() {
        tilName.setError(null);
        tilEmail.setError(null);
        tilPassword.setError(null);
        tilConfirm.setError(null);

        final String name = UiUtils.text(etName);
        final String email = UiUtils.text(etEmail).toLowerCase(Locale.ROOT);
        final String password = UiUtils.raw(etPassword);
        final String confirm = UiUtils.raw(etConfirm);

        boolean ok = true;
        if (name.length() < 2) {
            tilName.setError(getString(R.string.err_name));
            ok = false;
        }
        if (!Validator.isValidEmail(email)) {
            tilEmail.setError(getString(R.string.err_email));
            ok = false;
        }
        if (!Validator.isStrongPassword(password)) {
            tilPassword.setError(getString(R.string.err_password_weak));
            ok = false;
        }
        if (!password.equals(confirm)) {
            tilConfirm.setError(getString(R.string.err_password_match));
            ok = false;
        }
        if (ok && !cbTerms.isChecked()) {
            Toast.makeText(this, R.string.err_terms, Toast.LENGTH_SHORT).show();
            ok = false;
        }
        if (!ok) return;

        UiUtils.hideKeyboard(btnRegister);
        setLoading(true);
        AppExecutors.io(() -> {
            AppDatabase db = AppDatabase.get(this);
            if (db.userDao().findByEmail(email) != null) {
                AppExecutors.main(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    setLoading(false);
                    tilEmail.setError(getString(R.string.err_email_taken));
                });
                return;
            }
            User u = new User();
            u.name = name;
            u.email = email;
            u.salt = PasswordUtils.newSalt();
            u.passwordHash = PasswordUtils.hash(password, u.salt);
            u.createdAt = System.currentTimeMillis();
            long id = db.userDao().insert(u);
            Prefs.setUserId(getApplicationContext(), id);

            AppExecutors.main(() -> {
                if (isFinishing() || isDestroyed()) return;
                Toast.makeText(this, getString(R.string.welcome_user, UiUtils.firstName(name)),
                        Toast.LENGTH_SHORT).show();
                Intent i = new Intent(this, MainActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(i);
                finish();
            });
        });
    }

    private void setLoading(boolean loading) {
        btnRegister.setEnabled(!loading);
        progress.setVisibility(loading ? View.VISIBLE : View.GONE);
    }
}
