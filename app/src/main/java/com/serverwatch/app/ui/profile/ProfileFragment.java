package com.serverwatch.app.ui.profile;

import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.serverwatch.app.BuildConfig;
import com.serverwatch.app.R;
import com.serverwatch.app.data.AppDatabase;
import com.serverwatch.app.data.CheckResult;
import com.serverwatch.app.data.Incident;
import com.serverwatch.app.data.Monitor;
import com.serverwatch.app.data.User;
import com.serverwatch.app.monitor.WorkScheduler;
import com.serverwatch.app.ui.auth.LoginActivity;
import com.serverwatch.app.ui.lock.AppLock;
import com.serverwatch.app.util.AppExecutors;
import com.serverwatch.app.util.CsvBuilder;
import com.serverwatch.app.util.PasswordUtils;
import com.serverwatch.app.util.Prefs;
import com.serverwatch.app.util.TimeUtils;
import com.serverwatch.app.util.UiUtils;
import com.serverwatch.app.util.Validator;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Account, monitoring preferences, data export and app info. */
public class ProfileFragment extends Fragment {

    private static final int[] RETENTION_OPTIONS = {7, 30, 90};

    private TextView tvAvatar, tvName, tvEmail, tvSince;
    private View rowTheme, rowRetention;
    private User user;
    private long userId;

    private final ActivityResultLauncher<String> exportLauncher =
            registerForActivityResult(new ActivityResultContracts.CreateDocument("text/csv"), this::exportTo);

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_profile, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        userId = Prefs.getUserId(requireContext());
        tvAvatar = view.findViewById(R.id.tvAvatar);
        tvName = view.findViewById(R.id.tvName);
        tvEmail = view.findViewById(R.id.tvEmail);
        tvSince = view.findViewById(R.id.tvSince);

        // Account
        bindRow(view.findViewById(R.id.rowEditProfile), R.drawable.ic_edit, R.string.edit_profile, null)
                .setOnClickListener(v -> showEditProfile());
        bindRow(view.findViewById(R.id.rowPassword), R.drawable.ic_lock, R.string.change_password, null)
                .setOnClickListener(v -> showChangePassword());

        // Monitoring
        bindSwitch(view.findViewById(R.id.rowAlerts), R.drawable.ic_notifications, R.string.alerts,
                R.string.alerts_sub, Prefs.alertsEnabled(requireContext()),
                on -> Prefs.setAlertsEnabled(requireContext(), on));
        bindSwitch(view.findViewById(R.id.rowBackground), R.drawable.ic_refresh, R.string.background_checks,
                R.string.background_checks_sub, Prefs.backgroundEnabled(requireContext()), on -> {
                    Prefs.setBackgroundEnabled(requireContext(), on);
                    WorkScheduler.schedule(requireContext());
                });
        rowRetention = bindRow(view.findViewById(R.id.rowRetention), R.drawable.ic_history, R.string.retention, null);
        rowRetention.setOnClickListener(v -> showRetentionPicker());
        bindRow(view.findViewById(R.id.rowBattery), R.drawable.ic_battery, R.string.battery,
                getString(R.string.battery_sub))
                .setOnClickListener(v -> safeStart(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)));
        bindRow(view.findViewById(R.id.rowNotifSettings), R.drawable.ic_notifications,
                R.string.notification_settings, getString(R.string.notification_settings_sub))
                .setOnClickListener(v -> safeStart(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, requireContext().getPackageName())));
        rowTheme = bindRow(view.findViewById(R.id.rowTheme), R.drawable.ic_dark_mode, R.string.theme, null);
        rowTheme.setOnClickListener(v -> showThemePicker());

        // Security & look
        View rowLock = view.findViewById(R.id.rowAppLock);
        bindSwitch(rowLock, R.drawable.ic_fingerprint, R.string.app_lock, R.string.app_lock_sub,
                Prefs.appLockEnabled(requireContext()), on -> {
                    if (on && !AppLock.isAvailable(requireContext())) {
                        Toast.makeText(requireContext(), R.string.app_lock_unavailable, Toast.LENGTH_LONG).show();
                        ((MaterialSwitch) rowLock.findViewById(R.id.rowSwitch)).setChecked(false);
                        return;
                    }
                    Prefs.setAppLockEnabled(requireContext(), on);
                });
        View rowDynamic = view.findViewById(R.id.rowDynamic);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            bindSwitch(rowDynamic, R.drawable.ic_palette, R.string.dynamic_colors, R.string.dynamic_colors_sub,
                    Prefs.dynamicColors(requireContext()), on -> {
                        Prefs.setDynamicColors(requireContext(), on);
                        requireActivity().recreate();
                    });
        } else {
            rowDynamic.setVisibility(View.GONE);
        }

        // Data
        bindRow(view.findViewById(R.id.rowExport), R.drawable.ic_download, R.string.export_csv,
                getString(R.string.export_csv_sub))
                .setOnClickListener(v -> exportLauncher.launch("serverwatch-report-"
                        + new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date()) + ".csv"));
        bindRow(view.findViewById(R.id.rowClear), R.drawable.ic_delete, R.string.clear_history,
                getString(R.string.clear_history_sub))
                .setOnClickListener(v -> confirmClearHistory());

        // About
        bindRow(view.findViewById(R.id.rowPrivacy), R.drawable.ic_shield, R.string.privacy_policy, null)
                .setOnClickListener(v -> startActivity(new Intent(requireContext(), PrivacyPolicyActivity.class)));
        bindRow(view.findViewById(R.id.rowAbout), R.drawable.ic_info, R.string.about,
                getString(R.string.version_fmt, BuildConfig.VERSION_NAME))
                .setOnClickListener(v -> showAbout());
        bindRow(view.findViewById(R.id.rowLogout), R.drawable.ic_logout, R.string.logout, null)
                .setOnClickListener(v -> confirmLogout());
        View rowDelete = bindRow(view.findViewById(R.id.rowDelete), R.drawable.ic_delete,
                R.string.delete_account, getString(R.string.delete_account_sub));
        int red = ContextCompat.getColor(requireContext(), R.color.error);
        ((TextView) rowDelete.findViewById(R.id.rowTitle)).setTextColor(red);
        ((ImageView) rowDelete.findViewById(R.id.rowIcon)).setColorFilter(red);
        rowDelete.setOnClickListener(v -> confirmDeleteAccount());

        AppDatabase.get(requireContext()).userDao().observe(userId).observe(getViewLifecycleOwner(), u -> {
            if (u == null) return;
            user = u;
            tvAvatar.setText(UiUtils.initials(u.name));
            tvName.setText(u.name);
            tvEmail.setText(u.email);
            tvSince.setText(getString(R.string.member_since, TimeUtils.formatDate(u.createdAt)));
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        setSubtitle(rowTheme, getString(themeLabel(Prefs.getThemeMode(requireContext()))));
        int days = Prefs.getRetentionDays(requireContext());
        setSubtitle(rowRetention, getResources().getQuantityString(R.plurals.days_fmt, days, days));
    }

    // ---------- Rows ----------

    private interface Toggle { void set(boolean on); }

    private View bindRow(View row, @DrawableRes int icon, @StringRes int title, @Nullable String subtitle) {
        ((ImageView) row.findViewById(R.id.rowIcon)).setImageResource(icon);
        ((TextView) row.findViewById(R.id.rowTitle)).setText(title);
        setSubtitle(row, subtitle);
        return row;
    }

    private void bindSwitch(View row, @DrawableRes int icon, @StringRes int title, @StringRes int sub,
                            boolean checked, Toggle toggle) {
        bindRow(row, icon, title, getString(sub));
        MaterialSwitch sw = row.findViewById(R.id.rowSwitch);
        sw.setContentDescription(getString(title));
        sw.setChecked(checked);
        row.setOnClickListener(v -> sw.toggle());
        sw.setOnCheckedChangeListener((b, on) -> toggle.set(on));
    }

    private void setSubtitle(View row, @Nullable String subtitle) {
        TextView sub = row.findViewById(R.id.rowSubtitle);
        sub.setText(subtitle);
        sub.setVisibility(subtitle == null || subtitle.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private static int themeLabel(int mode) {
        if (mode == AppCompatDelegate.MODE_NIGHT_NO) return R.string.theme_light;
        if (mode == AppCompatDelegate.MODE_NIGHT_YES) return R.string.theme_dark;
        return R.string.theme_system;
    }

    private void safeStart(Intent i) {
        try {
            startActivity(i);
        } catch (Exception e) {
            Toast.makeText(requireContext(), R.string.setting_unavailable, Toast.LENGTH_SHORT).show();
        }
    }

    // ---------- Pickers ----------

    private void showThemePicker() {
        final int[] modes = {AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM,
                AppCompatDelegate.MODE_NIGHT_NO, AppCompatDelegate.MODE_NIGHT_YES};
        String[] labels = {getString(R.string.theme_system), getString(R.string.theme_light),
                getString(R.string.theme_dark)};
        int current = Prefs.getThemeMode(requireContext()), checked = 0;
        for (int i = 0; i < modes.length; i++) if (modes[i] == current) checked = i;
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.theme)
                .setSingleChoiceItems(labels, checked, (d, which) -> {
                    Prefs.setThemeMode(requireContext(), modes[which]);
                    d.dismiss();
                    AppCompatDelegate.setDefaultNightMode(modes[which]);
                })
                .show();
    }

    private void showRetentionPicker() {
        String[] labels = new String[RETENTION_OPTIONS.length];
        int current = Prefs.getRetentionDays(requireContext()), checked = 1;
        for (int i = 0; i < RETENTION_OPTIONS.length; i++) {
            labels[i] = getResources().getQuantityString(R.plurals.days_fmt, RETENTION_OPTIONS[i], RETENTION_OPTIONS[i]);
            if (RETENTION_OPTIONS[i] == current) checked = i;
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.retention)
                .setSingleChoiceItems(labels, checked, (d, which) -> {
                    Prefs.setRetentionDays(requireContext(), RETENTION_OPTIONS[which]);
                    setSubtitle(rowRetention, labels[which]);
                    d.dismiss();
                })
                .show();
    }

    // ---------- Export ----------

    private void exportTo(@Nullable Uri uri) {
        if (uri == null) return;
        final android.content.Context app = requireContext().getApplicationContext();
        AppExecutors.io(() -> {
            boolean ok;
            try {
                String csv = buildCsv(app);
                try (OutputStream out = app.getContentResolver().openOutputStream(uri)) {
                    if (out == null) throw new java.io.IOException("No output stream");
                    out.write(csv.getBytes(StandardCharsets.UTF_8));
                }
                ok = true;
            } catch (Exception e) {
                ok = false;
            }
            final boolean success = ok;
            AppExecutors.main(() -> Toast.makeText(app, success ? R.string.export_done : R.string.export_failed,
                    Toast.LENGTH_SHORT).show());
        });
    }

    private String buildCsv(android.content.Context app) {
        AppDatabase db = AppDatabase.get(app);
        SimpleDateFormat iso = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US);
        List<Monitor> monitors = db.monitorDao().getAll(userId);
        Map<Long, String> names = new HashMap<>();
        CsvBuilder csv = new CsvBuilder();

        csv.row("MONITORS").row("Name", "Type", "Target", "Interval (min)", "Status", "Last checked", "SSL expires");
        for (Monitor m : monitors) {
            names.put(m.id, m.name);
            String type = m.type == Monitor.TYPE_PORT ? "TCP port" : m.type == Monitor.TYPE_KEYWORD ? "Keyword" : "HTTP";
            String status = !m.active ? "Paused" : m.status == Monitor.STATUS_UP ? "Up"
                    : m.status == Monitor.STATUS_DOWN ? "Down" : "Pending";
            csv.row(m.name, type, m.target(), m.intervalMin, status,
                    m.lastCheckedAt > 0 ? iso.format(new Date(m.lastCheckedAt)) : "",
                    m.sslExpiresAt > 0 ? iso.format(new Date(m.sslExpiresAt)) : "");
        }
        csv.blank().row("INCIDENTS").row("Monitor", "Started", "Resolved", "Duration (min)", "Reason");
        for (Incident i : db.incidentDao().getAllForUser(userId)) {
            long end = i.isOngoing() ? System.currentTimeMillis() : i.resolvedAt;
            csv.row(i.monitorName, iso.format(new Date(i.startedAt)),
                    i.isOngoing() ? "Ongoing" : iso.format(new Date(i.resolvedAt)),
                    (end - i.startedAt) / 60_000, i.reason);
        }
        csv.blank().row("CHECKS").row("Monitor", "Time", "Result", "Response (ms)", "HTTP code", "Message");
        for (CheckResult c : db.checkDao().getAllForUser(userId)) {
            csv.row(names.get(c.monitorId), iso.format(new Date(c.checkedAt)), c.up ? "Up" : "Down",
                    c.responseMs, c.statusCode == 0 ? "" : c.statusCode, c.message);
        }
        return csv.toString();
    }

    private void confirmClearHistory() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.clear_history)
                .setMessage(R.string.clear_history_message)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.clear, (d, w) -> {
                    final android.content.Context app = requireContext().getApplicationContext();
                    AppExecutors.io(() -> {
                        AppDatabase db = AppDatabase.get(app);
                        db.runInTransaction(() -> {
                            db.checkDao().deleteAllForUser(userId);
                            db.incidentDao().deleteAllForUser(userId);
                        });
                        AppExecutors.main(() -> Toast.makeText(app, R.string.history_cleared, Toast.LENGTH_SHORT).show());
                    });
                })
                .show();
    }

    // ---------- Account dialogs ----------

    private void showEditProfile() {
        if (user == null) return;
        View form = getLayoutInflater().inflate(R.layout.dialog_edit_profile, null);
        TextInputLayout tilName = form.findViewById(R.id.tilName);
        TextInputEditText etName = form.findViewById(R.id.etName);
        TextInputEditText etPhone = form.findViewById(R.id.etPhone);
        form.findViewById(R.id.tilAge).setVisibility(View.GONE);
        etName.setText(user.name);
        etPhone.setText(user.phone);

        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.edit_profile)
                .setView(form)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save, null)
                .show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            tilName.setError(null);
            String name = UiUtils.text(etName);
            if (name.length() < 2) {
                tilName.setError(getString(R.string.err_name));
                return;
            }
            final User u = user;
            u.name = name;
            u.phone = UiUtils.text(etPhone);
            final android.content.Context app = requireContext().getApplicationContext();
            AppExecutors.io(() -> AppDatabase.get(app).userDao().update(u));
            Toast.makeText(requireContext(), R.string.profile_updated, Toast.LENGTH_SHORT).show();
            dialog.dismiss();
        });
    }

    private void showChangePassword() {
        if (user == null) return;
        View form = getLayoutInflater().inflate(R.layout.dialog_change_password, null);
        TextInputLayout tilCurrent = form.findViewById(R.id.tilCurrent);
        TextInputLayout tilNew = form.findViewById(R.id.tilNew);
        TextInputLayout tilConfirm = form.findViewById(R.id.tilConfirm);
        TextInputEditText etCurrent = form.findViewById(R.id.etCurrent);
        TextInputEditText etNew = form.findViewById(R.id.etNew);
        TextInputEditText etConfirm = form.findViewById(R.id.etConfirm);

        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.change_password)
                .setView(form)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save, null)
                .show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            tilCurrent.setError(null);
            tilNew.setError(null);
            tilConfirm.setError(null);
            String current = UiUtils.raw(etCurrent);
            String newPw = UiUtils.raw(etNew);
            String confirm = UiUtils.raw(etConfirm);
            boolean ok = true;
            if (!Validator.isStrongPassword(newPw)) { tilNew.setError(getString(R.string.err_password_weak)); ok = false; }
            if (!newPw.equals(confirm)) { tilConfirm.setError(getString(R.string.err_password_match)); ok = false; }
            if (!ok) return;

            final User u = user;
            final android.content.Context app = requireContext().getApplicationContext();
            AppExecutors.io(() -> {
                boolean valid = PasswordUtils.verify(current, u.salt, u.passwordHash);
                if (valid) {
                    u.salt = PasswordUtils.newSalt();
                    u.passwordHash = PasswordUtils.hash(newPw, u.salt);
                    AppDatabase.get(app).userDao().update(u);
                }
                AppExecutors.main(() -> {
                    if (valid) {
                        Toast.makeText(app, R.string.password_changed, Toast.LENGTH_SHORT).show();
                        dialog.dismiss();
                    } else {
                        tilCurrent.setError(getString(R.string.err_current_password));
                    }
                });
            });
        });
    }

    private void showAbout() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.app_name)
                .setIcon(R.mipmap.ic_launcher)
                .setMessage(getString(R.string.about_text, BuildConfig.VERSION_NAME))
                .setPositiveButton(R.string.ok, null)
                .show();
    }

    private void confirmLogout() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.logout)
                .setMessage(R.string.logout_message)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.logout, (d, w) -> {
                    WorkScheduler.cancel(requireContext());
                    Prefs.clearSession(requireContext());
                    AppLock.reset();
                    com.serverwatch.app.widget.StatusWidgetProvider.updateAll(requireContext());
                    goToLogin();
                })
                .show();
    }

    private void confirmDeleteAccount() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.delete_account)
                .setMessage(R.string.delete_account_message)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete, (d, w) -> {
                    final android.content.Context app = requireContext().getApplicationContext();
                    WorkScheduler.cancel(app);
                    AppExecutors.io(() -> {
                        AppDatabase db = AppDatabase.get(app);
                        db.runInTransaction(() -> {
                            db.checkDao().deleteAllForUser(userId);
                            db.incidentDao().deleteAllForUser(userId);
                            db.monitorDao().deleteAllForUser(userId);
                            User u = db.userDao().findById(userId);
                            if (u != null) db.userDao().delete(u);
                        });
                        Prefs.clearSession(app);
                        AppExecutors.main(() -> {
                            Toast.makeText(app, R.string.account_deleted, Toast.LENGTH_LONG).show();
                            goToLogin();
                        });
                    });
                })
                .show();
    }

    private void goToLogin() {
        if (getActivity() == null) return;
        Intent i = new Intent(getActivity(), LoginActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(i);
        getActivity().finish();
    }
}
