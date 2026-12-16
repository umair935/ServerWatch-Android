package com.serverwatch.app.ui.monitors;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.ContextCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.serverwatch.app.R;
import com.serverwatch.app.data.AppDatabase;
import com.serverwatch.app.data.Monitor;
import com.serverwatch.app.monitor.CheckOutcome;
import com.serverwatch.app.monitor.MonitorChecker;
import com.serverwatch.app.monitor.MonitorRepository;
import com.serverwatch.app.monitor.NetworkUtils;
import com.serverwatch.app.ui.lock.SecureActivity;
import com.serverwatch.app.util.AppExecutors;
import com.serverwatch.app.util.Formatters;
import com.serverwatch.app.util.Prefs;
import com.serverwatch.app.util.UiUtils;
import com.serverwatch.app.util.UrlUtils;
import com.serverwatch.app.util.Validator;

/** Create or edit a monitor, with a "Test connection" button. */
public class AddEditMonitorActivity extends SecureActivity {

    public static final String EXTRA_ID = "monitor_id";

    static final int[] INTERVALS = {15, 30, 60, 180, 360, 720, 1440};
    static final int[] TIMEOUTS = {5, 10, 20, 30};

    private TextInputLayout tilName, tilUrl, tilKeyword, tilHost, tilPort, tilGroup;
    private TextInputEditText etName, etUrl, etKeyword, etHost, etPort;
    private MaterialAutoCompleteTextView actvInterval, actvTimeout, actvGroup;
    private MaterialButtonToggleGroup toggleType;
    private MaterialSwitch switchNotify, switchActive;
    private View urlGroup, portGroup;
    private TextView tvTestResult;
    private MaterialButton btnTest;
    private CircularProgressIndicator testProgress;

    private Monitor editing;
    private String[] intervalLabels, timeoutLabels;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_edit_monitor);
        UiUtils.applySystemBarPadding(findViewById(R.id.root), true, true);
        bind();

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());
        toolbar.inflateMenu(R.menu.menu_add_edit);
        toolbar.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.action_delete) {
                confirmDelete();
                return true;
            }
            return false;
        });

        intervalLabels = new String[INTERVALS.length];
        for (int i = 0; i < INTERVALS.length; i++) intervalLabels[i] = intervalLabel(INTERVALS[i]);
        timeoutLabels = new String[TIMEOUTS.length];
        for (int i = 0; i < TIMEOUTS.length; i++) timeoutLabels[i] = getResources().getQuantityString(R.plurals.seconds_fmt, TIMEOUTS[i], TIMEOUTS[i]);
        actvInterval.setSimpleItems(intervalLabels);
        actvTimeout.setSimpleItems(timeoutLabels);

        toggleType.addOnButtonCheckedListener((g, id, checked) -> { if (checked) renderType(); });
        btnTest.setOnClickListener(v -> testConnection());
        findViewById(R.id.btnSave).setOnClickListener(v -> save());

        long id = getIntent().getLongExtra(EXTRA_ID, -1);
        if (id > 0) {
            toolbar.setTitle(R.string.edit_monitor);
            AppExecutors.io(() -> {
                Monitor m = AppDatabase.get(this).monitorDao().getById(id);
                AppExecutors.main(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (m == null) { finish(); return; }
                    editing = m;
                    if (savedInstanceState == null) populate(m);
                });
            });
        } else {
            toolbar.setTitle(R.string.add_monitor);
            toolbar.getMenu().findItem(R.id.action_delete).setVisible(false);
            if (savedInstanceState == null) {
                toggleType.check(R.id.btnTypeHttp);
                actvInterval.setText(intervalLabels[0], false);
                actvTimeout.setText(timeoutLabels[1], false);
            }
        }
        renderType();

        // Suggest existing groups while typing.
        final long userId = Prefs.getUserId(this);
        AppExecutors.io(() -> {
            java.util.List<String> groups = AppDatabase.get(this).monitorDao().getGroups(userId);
            AppExecutors.main(() -> {
                if (!isFinishing()) actvGroup.setSimpleItems(groups.toArray(new String[0]));
            });
        });
    }

    @Override
    protected void onRestoreInstanceState(Bundle state) {
        super.onRestoreInstanceState(state);
        renderType();
    }

    private void bind() {
        tilName = findViewById(R.id.tilName);
        tilUrl = findViewById(R.id.tilUrl);
        tilKeyword = findViewById(R.id.tilKeyword);
        tilHost = findViewById(R.id.tilHost);
        tilPort = findViewById(R.id.tilPort);
        tilGroup = findViewById(R.id.tilGroup);
        actvGroup = findViewById(R.id.actvGroup);
        etName = findViewById(R.id.etName);
        etUrl = findViewById(R.id.etUrl);
        etKeyword = findViewById(R.id.etKeyword);
        etHost = findViewById(R.id.etHost);
        etPort = findViewById(R.id.etPort);
        actvInterval = findViewById(R.id.actvInterval);
        actvTimeout = findViewById(R.id.actvTimeout);
        toggleType = findViewById(R.id.toggleType);
        switchNotify = findViewById(R.id.switchNotify);
        switchActive = findViewById(R.id.switchActive);
        urlGroup = findViewById(R.id.urlGroup);
        portGroup = findViewById(R.id.portGroup);
        tvTestResult = findViewById(R.id.tvTestResult);
        btnTest = findViewById(R.id.btnTest);
        testProgress = findViewById(R.id.testProgress);
    }

    private String intervalLabel(int min) {
        if (min < 60) return getResources().getQuantityString(R.plurals.every_minutes, min, min);
        if (min < 1440) return getResources().getQuantityString(R.plurals.every_hours, min / 60, min / 60);
        return getString(R.string.every_day);
    }

    private int selectedType() {
        int id = toggleType.getCheckedButtonId();
        if (id == R.id.btnTypeKeyword) return Monitor.TYPE_KEYWORD;
        if (id == R.id.btnTypePort) return Monitor.TYPE_PORT;
        return Monitor.TYPE_HTTP;
    }

    private void renderType() {
        int t = selectedType();
        urlGroup.setVisibility(t == Monitor.TYPE_PORT ? View.GONE : View.VISIBLE);
        tilKeyword.setVisibility(t == Monitor.TYPE_KEYWORD ? View.VISIBLE : View.GONE);
        portGroup.setVisibility(t == Monitor.TYPE_PORT ? View.VISIBLE : View.GONE);
    }

    private void populate(Monitor m) {
        etName.setText(m.name);
        actvGroup.setText(m.groupName, false);
        toggleType.check(m.type == Monitor.TYPE_KEYWORD ? R.id.btnTypeKeyword
                : m.type == Monitor.TYPE_PORT ? R.id.btnTypePort : R.id.btnTypeHttp);
        etUrl.setText(m.url);
        etKeyword.setText(m.keyword);
        etHost.setText(m.host);
        if (m.port > 0) etPort.setText(String.valueOf(m.port));
        actvInterval.setText(intervalLabels[indexOf(INTERVALS, m.intervalMin, 0)], false);
        actvTimeout.setText(timeoutLabels[indexOf(TIMEOUTS, m.timeoutSec, 1)], false);
        switchNotify.setChecked(m.notify);
        switchActive.setChecked(m.active);
        renderType();
    }

    private static int indexOf(int[] arr, int value, int fallback) {
        for (int i = 0; i < arr.length; i++) if (arr[i] == value) return i;
        return fallback;
    }

    private int selectedIndex(MaterialAutoCompleteTextView v, String[] labels, int fallback) {
        String t = v.getText() == null ? "" : v.getText().toString();
        for (int i = 0; i < labels.length; i++) if (labels[i].equals(t)) return i;
        return fallback;
    }

    /** Validates the form and returns a monitor with the entered values, or null. */
    private Monitor readForm() {
        tilName.setError(null);
        tilUrl.setError(null);
        tilKeyword.setError(null);
        tilHost.setError(null);
        tilPort.setError(null);
        tilGroup.setError(null);

        int type = selectedType();
        String group = actvGroup.getText() == null ? "" : actvGroup.getText().toString().trim();
        String name = UiUtils.text(etName);
        String url = UrlUtils.normalizeUrl(UiUtils.text(etUrl));
        String keyword = UiUtils.text(etKeyword);
        String host = UiUtils.text(etHost);
        int port = Validator.parseIntOrNeg(UiUtils.text(etPort));

        View firstError = null;
        if (name.isEmpty() || name.length() > 40) {
            tilName.setError(getString(R.string.err_monitor_name));
            firstError = tilName;
        }
        if (type != Monitor.TYPE_PORT && !UrlUtils.isValidHttpUrl(url)) {
            tilUrl.setError(getString(R.string.err_url));
            if (firstError == null) firstError = tilUrl;
        }
        if (type == Monitor.TYPE_KEYWORD && (keyword.isEmpty() || keyword.length() > 100)) {
            tilKeyword.setError(getString(R.string.err_keyword));
            if (firstError == null) firstError = tilKeyword;
        }
        if (type == Monitor.TYPE_PORT) {
            if (!UrlUtils.isValidHost(host)) {
                tilHost.setError(getString(R.string.err_host));
                if (firstError == null) firstError = tilHost;
            }
            if (!UrlUtils.isValidPort(port)) {
                tilPort.setError(getString(R.string.err_port));
                if (firstError == null) firstError = tilPort;
            }
        }
        if (group.length() > 30) {
            tilGroup.setError(getString(R.string.err_group));
            if (firstError == null) firstError = tilGroup;
        }
        if (firstError != null) {
            firstError.requestFocus();
            return null;
        }

        Monitor m = new Monitor();
        m.name = name;
        m.type = type;
        m.url = type == Monitor.TYPE_PORT ? null : url;
        m.keyword = type == Monitor.TYPE_KEYWORD ? keyword : null;
        m.host = type == Monitor.TYPE_PORT ? host : null;
        m.port = type == Monitor.TYPE_PORT ? port : 0;
        m.intervalMin = INTERVALS[selectedIndex(actvInterval, intervalLabels, 0)];
        m.timeoutSec = TIMEOUTS[selectedIndex(actvTimeout, timeoutLabels, 1)];
        m.notify = switchNotify.isChecked();
        m.active = switchActive.isChecked();
        m.groupName = group.isEmpty() ? null : group;
        if (type != Monitor.TYPE_PORT) etUrl.setText(url); // show the normalised URL
        return m;
    }

    private void testConnection() {
        Monitor m = readForm();
        if (m == null) return;
        if (!NetworkUtils.isOnline(this)) {
            showTestResult(false, getString(R.string.offline));
            return;
        }
        UiUtils.hideKeyboard(btnTest);
        btnTest.setEnabled(false);
        testProgress.setVisibility(View.VISIBLE);
        tvTestResult.setVisibility(View.GONE);
        AppExecutors.network(() -> {
            CheckOutcome o = MonitorChecker.check(m);
            AppExecutors.main(() -> {
                if (isFinishing() || isDestroyed()) return;
                btnTest.setEnabled(true);
                testProgress.setVisibility(View.GONE);
                String detail = o.up
                        ? getString(R.string.test_ok, o.message, Formatters.responseTime(o.responseMs))
                        : getString(R.string.test_fail, o.message);
                showTestResult(o.up, detail);
            });
        });
    }

    private void showTestResult(boolean ok, String text) {
        tvTestResult.setVisibility(View.VISIBLE);
        tvTestResult.setText(text);
        tvTestResult.setTextColor(ContextCompat.getColor(this, ok ? R.color.success : R.color.error));
    }

    private void save() {
        Monitor form = readForm();
        if (form == null) return;
        UiUtils.hideKeyboard(etName);

        final boolean isNew = editing == null;
        final Monitor m;
        if (isNew) {
            m = form;
            m.userId = Prefs.getUserId(this);
            m.createdAt = System.currentTimeMillis();
        } else {
            m = editing;
            boolean targetChanged = m.type != form.type || !eq(m.url, form.url) || !eq(m.host, form.host)
                    || m.port != form.port || !eq(m.keyword, form.keyword);
            m.name = form.name;
            m.type = form.type;
            m.url = form.url;
            m.keyword = form.keyword;
            m.host = form.host;
            m.port = form.port;
            m.intervalMin = form.intervalMin;
            m.timeoutSec = form.timeoutSec;
            m.notify = form.notify;
            m.active = form.active;
            m.groupName = form.groupName;
            if (targetChanged) {
                m.sslExpiresAt = 0;
                m.sslWarnedAt = 0;
            }
        }

        final android.content.Context app = getApplicationContext();
        AppExecutors.io(() -> {
            AppDatabase db = AppDatabase.get(app);
            if (isNew && db.monitorDao().count(m.userId) >= Monitor.MAX_MONITORS) {
                AppExecutors.main(() -> Toast.makeText(app,
                        getString(R.string.err_max_monitors, Monitor.MAX_MONITORS), Toast.LENGTH_LONG).show());
                return;
            }
            if (isNew) m.id = db.monitorDao().insert(m);
            else db.monitorDao().update(m);
            // Run the first check right away so the user sees a status immediately.
            if (m.active && NetworkUtils.isOnline(app)) {
                AppExecutors.network(() -> MonitorRepository.runCheck(app, m.id));
            }
            AppExecutors.main(() -> {
                Toast.makeText(app, isNew ? R.string.monitor_added : R.string.monitor_updated,
                        Toast.LENGTH_SHORT).show();
                finish();
            });
        });
    }

    private static boolean eq(String a, String b) {
        return a == null ? b == null : a.equals(b);
    }

    private void confirmDelete() {
        if (editing == null) return;
        new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.delete_monitor_title, editing.name))
                .setMessage(R.string.delete_monitor_message)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete, (d, w) -> {
                    final Monitor m = editing;
                    final android.content.Context app = getApplicationContext();
                    AppExecutors.io(() -> {
                        MonitorRepository.deleteMonitor(app, m);
                        AppExecutors.main(() -> {
                            Toast.makeText(app, R.string.monitor_deleted, Toast.LENGTH_SHORT).show();
                            setResult(RESULT_FIRST_USER);
                            finish();
                        });
                    });
                })
                .show();
    }
}
