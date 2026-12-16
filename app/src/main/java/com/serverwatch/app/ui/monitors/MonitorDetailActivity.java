package com.serverwatch.app.ui.monitors;

import android.app.Activity;
import android.app.ActivityOptions;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.util.TypedValue;
import android.view.Window;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.lifecycle.LiveData;
import androidx.core.content.ContextCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.transition.platform.MaterialContainerTransform;
import com.google.android.material.transition.platform.MaterialContainerTransformSharedElementCallback;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.serverwatch.app.R;
import com.serverwatch.app.data.AppDatabase;
import com.serverwatch.app.data.CheckDao;
import com.serverwatch.app.data.CheckResult;
import com.serverwatch.app.data.Incident;
import com.serverwatch.app.data.Monitor;
import com.serverwatch.app.data.UptimeStats;
import com.serverwatch.app.monitor.MonitorRepository;
import com.serverwatch.app.monitor.NetworkUtils;
import com.serverwatch.app.ui.lock.SecureActivity;
import com.serverwatch.app.util.AppExecutors;
import com.serverwatch.app.util.ReportBuilder;
import com.serverwatch.app.util.Formatters;
import com.serverwatch.app.util.TimeUtils;
import com.serverwatch.app.util.UiUtils;

import java.util.Calendar;
import java.util.List;

/** Everything about one monitor: status, uptime, SSL, response chart, checks and incidents. */
public class MonitorDetailActivity extends SecureActivity {

    public static final String EXTRA_ID = "monitor_id";
    private static final String SHARED_NAME = "monitor_detail_container";

    /** Opens the detail screen; the tapped card grows into it (Material container transform). */
    public static void open(Activity from, long monitorId, View card) {
        Intent i = new Intent(from, MonitorDetailActivity.class).putExtra(EXTRA_ID, monitorId);
        if (card != null && card.isAttachedToWindow()) {
            ActivityOptions o = ActivityOptions.makeSceneTransitionAnimation(from, card, SHARED_NAME);
            from.startActivity(i, o.toBundle());
        } else {
            from.startActivity(i);
        }
    }

    private long monitorId;
    private UptimeBarsView bars;
    private TextView tvBarsSummary;
    private LiveData<List<CheckResult>> chartLive;

    private Monitor monitor;
    private MaterialToolbar toolbar;
    private View statusCard, sslCard;
    private TextView tvStatus, tvStatusSince, tvTarget, tvLastMessage, tvSsl, tvSslSub;
    private TextView tvUp24, tvUp7, tvUp30, tvAvg24;
    private ImageView ivSsl;
    private ResponseChartView chart;
    private LinearLayout checksList, incidentsList;
    private TextView tvNoChecks, tvNoIncidents;
    private MaterialButton btnCheckNow, btnPause, btnOpen;
    private LinearProgressIndicator progress;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        getWindow().requestFeature(Window.FEATURE_ACTIVITY_TRANSITIONS);
        setEnterSharedElementCallback(new MaterialContainerTransformSharedElementCallback());
        getWindow().setSharedElementEnterTransition(containerTransform(420));
        getWindow().setSharedElementReturnTransition(containerTransform(320));
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_monitor_detail);
        findViewById(android.R.id.content).setTransitionName(SHARED_NAME);
        UiUtils.applySystemBarPadding(findViewById(R.id.root), true, true);

        long id = getIntent().getLongExtra(EXTRA_ID, -1);
        if (id <= 0) { finish(); return; }
        monitorId = id;

        toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());
        toolbar.inflateMenu(R.menu.menu_monitor_detail);
        toolbar.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.action_edit) {
                startActivity(new Intent(this, AddEditMonitorActivity.class)
                        .putExtra(AddEditMonitorActivity.EXTRA_ID, id));
                return true;
            } else if (item.getItemId() == R.id.action_share) {
                ReportBuilder.shareMonitor(this, id);
                return true;
            } else if (item.getItemId() == R.id.action_delete) {
                confirmDelete();
                return true;
            }
            return false;
        });

        statusCard = findViewById(R.id.statusCard);
        sslCard = findViewById(R.id.sslCard);
        tvStatus = findViewById(R.id.tvStatus);
        tvStatusSince = findViewById(R.id.tvStatusSince);
        tvTarget = findViewById(R.id.tvTarget);
        tvLastMessage = findViewById(R.id.tvLastMessage);
        tvSsl = findViewById(R.id.tvSsl);
        tvSslSub = findViewById(R.id.tvSslSub);
        ivSsl = findViewById(R.id.ivSsl);
        tvUp24 = findViewById(R.id.tvUptime24);
        tvUp7 = findViewById(R.id.tvUptime7);
        tvUp30 = findViewById(R.id.tvUptime30);
        tvAvg24 = findViewById(R.id.tvAvg24);
        chart = findViewById(R.id.chart);
        checksList = findViewById(R.id.checksList);
        incidentsList = findViewById(R.id.incidentsList);
        tvNoChecks = findViewById(R.id.tvNoChecks);
        tvNoIncidents = findViewById(R.id.tvNoIncidents);
        btnCheckNow = findViewById(R.id.btnCheckNow);
        btnPause = findViewById(R.id.btnPause);
        btnOpen = findViewById(R.id.btnOpen);
        progress = findViewById(R.id.progress);
        bars = findViewById(R.id.uptimeBars);
        tvBarsSummary = findViewById(R.id.tvBarsSummary);

        btnCheckNow.setOnClickListener(v -> checkNow());
        btnPause.setOnClickListener(v -> togglePause());
        btnOpen.setOnClickListener(v -> openInBrowser());

        AppDatabase db = AppDatabase.get(this);
        db.monitorDao().observe(id).observe(this, m -> {
            if (m == null) { finish(); return; } // deleted
            monitor = m;
            renderMonitor();
        });

        CheckDao checks = db.checkDao();
        long now = System.currentTimeMillis();
        checks.observeStats(id, now - TimeUtils.DAY).observe(this, s -> {
            tvUp24.setText(pct(s));
            tvAvg24.setText(s == null ? "—" : Formatters.responseTime(s.avgResponseMs()));
        });
        checks.observeStats(id, now - 7 * TimeUtils.DAY).observe(this, s -> tvUp7.setText(pct(s)));
        checks.observeStats(id, now - 30 * TimeUtils.DAY).observe(this, s -> tvUp30.setText(pct(s)));
        checks.observeRecent(id, 15).observe(this, this::renderChecks);
        checks.observeStats(id, now - 30 * TimeUtils.DAY).observe(this, s -> tvBarsSummary.setText(
                getString(R.string.bars_summary, pct(s))));
        checks.observeDaily(id, daysAgoStart(UptimeBarsView.DAYS - 1)).observe(this, bars::setData);

        MaterialButtonToggleGroup range = findViewById(R.id.toggleRange);
        range.addOnButtonCheckedListener((g, checkedId, isChecked) -> {
            if (!isChecked) return;
            long span = checkedId == R.id.btnRange30d ? 30 * TimeUtils.DAY
                    : checkedId == R.id.btnRange7d ? 7 * TimeUtils.DAY : TimeUtils.DAY;
            observeChart(span);
        });
        range.check(R.id.btnRange24h);
        db.incidentDao().observeForMonitor(id, 10).observe(this, this::renderIncidents);
    }

    private void observeChart(long span) {
        if (chartLive != null) chartLive.removeObservers(this);
        chartLive = AppDatabase.get(this).checkDao().observeSince(monitorId, System.currentTimeMillis() - span);
        chartLive.observe(this, list -> {
            chart.setData(list);
            chart.setAlpha(0f);
            chart.animate().alpha(1f).setDuration(250).start();
        });
    }

    /** Local midnight, {@code days} days ago. */
    private static long daysAgoStart(int days) {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        c.add(Calendar.DAY_OF_YEAR, -days);
        return c.getTimeInMillis();
    }

    private MaterialContainerTransform containerTransform(long duration) {
        MaterialContainerTransform t = new MaterialContainerTransform();
        t.addTarget(android.R.id.content);
        t.setDuration(duration);
        TypedValue tv = new TypedValue();
        getTheme().resolveAttribute(android.R.attr.colorBackground, tv, true);
        t.setAllContainerColors(tv.data);
        return t;
    }

    private static String pct(UptimeStats s) {
        return s == null ? "—" : Formatters.percent(s.percent());
    }

    private void renderMonitor() {
        Monitor m = monitor;
        long now = System.currentTimeMillis();
        toolbar.setTitle(m.name);
        int color = ContextCompat.getColor(this, UiUtils.statusColor(m));
        UiUtils.tint(statusCard, color);
        tvStatus.setText(UiUtils.statusLabel(m));
        tvTarget.setText(m.target());

        if (!m.active) {
            tvStatusSince.setText(R.string.paused_hint);
        } else if (m.status == Monitor.STATUS_PENDING || m.statusSince <= 0) {
            tvStatusSince.setText(R.string.waiting_first_check);
        } else {
            int res = m.status == Monitor.STATUS_UP ? R.string.up_for : R.string.down_for;
            tvStatusSince.setText(getString(res, Formatters.duration(now - m.statusSince)));
        }
        tvLastMessage.setText(m.lastCheckedAt > 0
                ? getString(R.string.last_result, m.lastMessage == null ? "" : m.lastMessage,
                Formatters.ago(m.lastCheckedAt, now))
                : getString(R.string.not_checked_yet));

        // SSL certificate card (HTTPS only)
        if (m.type != Monitor.TYPE_PORT && m.sslExpiresAt > 0) {
            sslCard.setVisibility(View.VISIBLE);
            long days = (m.sslExpiresAt - now) / TimeUtils.DAY;
            int sslColor;
            if (m.sslExpiresAt < now) {
                tvSsl.setText(R.string.ssl_expired);
                sslColor = R.color.error;
            } else {
                tvSsl.setText(getResources().getQuantityString(R.plurals.ssl_valid_days, (int) days, (int) days));
                sslColor = days <= MonitorRepository.SSL_WARN_DAYS ? R.color.warning : R.color.success;
            }
            tvSslSub.setText(getString(R.string.ssl_expires_on, TimeUtils.formatDate(m.sslExpiresAt)));
            ivSsl.setColorFilter(ContextCompat.getColor(this, sslColor));
        } else {
            sslCard.setVisibility(View.GONE);
        }

        btnPause.setText(m.active ? R.string.pause : R.string.resume);
        btnPause.setIconResource(m.active ? R.drawable.ic_pause : R.drawable.ic_play);
        btnCheckNow.setEnabled(progress.getVisibility() != View.VISIBLE);
        btnOpen.setVisibility(m.type == Monitor.TYPE_PORT ? View.GONE : View.VISIBLE);
    }

    private void renderChecks(List<CheckResult> list) {
        checksList.removeAllViews();
        boolean empty = list == null || list.isEmpty();
        tvNoChecks.setVisibility(empty ? View.VISIBLE : View.GONE);
        if (empty) return;
        LayoutInflater inf = LayoutInflater.from(this);
        for (int i = 0; i < Math.min(15, list.size()); i++) {
            CheckResult c = list.get(i);
            View row = inf.inflate(R.layout.item_check, checksList, false);
            UiUtils.tint(row.findViewById(R.id.dot), ContextCompat.getColor(this, c.up ? R.color.success : R.color.error));
            ((TextView) row.findViewById(R.id.tvTime)).setText(TimeUtils.formatDateTime(this, c.checkedAt));
            ((TextView) row.findViewById(R.id.tvMessage)).setText(c.message);
            ((TextView) row.findViewById(R.id.tvMs)).setText(Formatters.responseTime(c.responseMs));
            checksList.addView(row);
        }
    }

    private void renderIncidents(List<Incident> list) {
        incidentsList.removeAllViews();
        boolean empty = list == null || list.isEmpty();
        tvNoIncidents.setVisibility(empty ? View.VISIBLE : View.GONE);
        if (empty) return;
        long now = System.currentTimeMillis();
        LayoutInflater inf = LayoutInflater.from(this);
        for (Incident inc : list) {
            View row = inf.inflate(R.layout.item_check, incidentsList, false);
            UiUtils.tint(row.findViewById(R.id.dot),
                    ContextCompat.getColor(this, inc.isOngoing() ? R.color.error : R.color.warning));
            ((TextView) row.findViewById(R.id.tvTime)).setText(TimeUtils.formatDateTime(this, inc.startedAt));
            ((TextView) row.findViewById(R.id.tvMessage)).setText(inc.reason);
            ((TextView) row.findViewById(R.id.tvMs)).setText(inc.isOngoing()
                    ? getString(R.string.ongoing)
                    : Formatters.duration(inc.durationMs(now)));
            incidentsList.addView(row);
        }
    }

    private void checkNow() {
        if (monitor == null) return;
        if (!NetworkUtils.isOnline(this)) {
            Toast.makeText(this, R.string.offline, Toast.LENGTH_SHORT).show();
            return;
        }
        progress.setVisibility(View.VISIBLE);
        btnCheckNow.setEnabled(false);
        final long id = monitor.id;
        final android.content.Context app = getApplicationContext();
        AppExecutors.network(() -> {
            MonitorRepository.runCheck(app, id);
            AppExecutors.main(() -> {
                if (isFinishing() || isDestroyed()) return;
                progress.setVisibility(View.GONE);
                btnCheckNow.setEnabled(true);
            });
        });
    }

    private void togglePause() {
        if (monitor == null) return;
        final Monitor m = monitor;
        m.active = !m.active;
        final android.content.Context app = getApplicationContext();
        AppExecutors.io(() -> AppDatabase.get(app).monitorDao().update(m));
        Toast.makeText(this, m.active ? R.string.monitor_resumed : R.string.monitor_paused, Toast.LENGTH_SHORT).show();
    }

    private void openInBrowser() {
        if (monitor == null || monitor.url == null) return;
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(monitor.url)));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, R.string.no_browser, Toast.LENGTH_SHORT).show();
        }
    }

    private void confirmDelete() {
        if (monitor == null) return;
        final Monitor m = monitor;
        new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.delete_monitor_title, m.name))
                .setMessage(R.string.delete_monitor_message)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete, (d, w) -> {
                    final android.content.Context app = getApplicationContext();
                    AppExecutors.io(() -> {
                        MonitorRepository.deleteMonitor(app, m);
                        AppExecutors.main(() -> Toast.makeText(app, R.string.monitor_deleted, Toast.LENGTH_SHORT).show());
                    });
                })
                .show();
    }
}
