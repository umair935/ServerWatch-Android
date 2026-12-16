package com.serverwatch.app.util;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;

import com.serverwatch.app.R;
import com.serverwatch.app.data.AppDatabase;
import com.serverwatch.app.data.Monitor;
import com.serverwatch.app.data.UptimeStats;

import java.util.List;

/** Builds plain-text status reports and opens the Android share sheet. */
public final class ReportBuilder {

    private ReportBuilder() { }

    /** Overall status of every monitor (e.g. to send to a client or a team chat). */
    public static void shareOverview(Activity activity) {
        final Context app = activity.getApplicationContext();
        AppExecutors.io(() -> {
            AppDatabase db = AppDatabase.get(app);
            long now = System.currentTimeMillis();
            List<Monitor> monitors = db.monitorDao().getAll(Prefs.getUserId(app));
            StringBuilder sb = new StringBuilder(app.getString(R.string.report_overview_title)).append('\n')
                    .append(TimeUtils.formatDateTime(app, now)).append("\n\n");
            int down = 0;
            for (Monitor m : monitors) {
                if (m.active && m.status == Monitor.STATUS_DOWN) down++;
                UptimeStats s = db.checkDao().getStats(m.id, now - TimeUtils.DAY);
                sb.append(icon(m)).append(' ').append(m.name);
                if (m.hasGroup()) sb.append(" [").append(m.groupName).append(']');
                sb.append(" — ").append(app.getString(UiUtils.statusLabel(m)))
                        .append(" · ").append(Formatters.percent(s == null ? -1 : s.percent()))
                        .append(' ').append(app.getString(R.string.report_24h)).append('\n');
            }
            if (monitors.isEmpty()) sb.append(app.getString(R.string.headline_empty)).append('\n');
            sb.append('\n').append(down == 0 ? app.getString(R.string.headline_all_up)
                    : app.getResources().getQuantityString(R.plurals.headline_down, down, down));
            sb.append("\n— ").append(app.getString(R.string.report_footer));
            final String text = sb.toString();
            AppExecutors.main(() -> send(activity, app.getString(R.string.report_overview_title), text));
        });
    }

    /** Detailed report for one monitor. */
    public static void shareMonitor(Activity activity, long monitorId) {
        final Context app = activity.getApplicationContext();
        AppExecutors.io(() -> {
            AppDatabase db = AppDatabase.get(app);
            Monitor m = db.monitorDao().getById(monitorId);
            if (m == null) return;
            long now = System.currentTimeMillis();
            UptimeStats d1 = db.checkDao().getStats(m.id, now - TimeUtils.DAY);
            UptimeStats d7 = db.checkDao().getStats(m.id, now - 7 * TimeUtils.DAY);
            UptimeStats d30 = db.checkDao().getStats(m.id, now - 30 * TimeUtils.DAY);
            int incidents = db.incidentDao().countSince(m.id, now - 30 * TimeUtils.DAY);

            StringBuilder sb = new StringBuilder()
                    .append(app.getString(R.string.report_monitor_title, m.name)).append('\n')
                    .append(m.target()).append("\n\n")
                    .append(icon(m)).append(' ').append(app.getString(UiUtils.statusLabel(m)));
            if (m.active && m.statusSince > 0 && m.status != Monitor.STATUS_PENDING) {
                sb.append(" (").append(Formatters.duration(now - m.statusSince)).append(')');
            }
            sb.append('\n').append(app.getString(R.string.report_uptime,
                    pct(d1), pct(d7), pct(d30))).append('\n')
                    .append(app.getString(R.string.report_avg,
                            Formatters.responseTime(d1 == null ? -1 : d1.avgResponseMs()))).append('\n')
                    .append(app.getString(R.string.report_incidents, incidents)).append('\n');
            if (m.sslExpiresAt > 0) {
                sb.append(app.getString(R.string.report_ssl, TimeUtils.formatDate(m.sslExpiresAt))).append('\n');
            }
            sb.append('\n').append(TimeUtils.formatDateTime(app, now))
                    .append("\n— ").append(app.getString(R.string.report_footer));
            final String text = sb.toString();
            AppExecutors.main(() -> send(activity, m.name, text));
        });
    }

    private static String pct(UptimeStats s) {
        return Formatters.percent(s == null ? -1 : s.percent());
    }

    private static String icon(Monitor m) {
        if (!m.active) return "⏸";
        if (m.status == Monitor.STATUS_UP) return "🟢";
        if (m.status == Monitor.STATUS_DOWN) return "🔴";
        return "🟡";
    }

    private static void send(Activity activity, String subject, String text) {
        if (activity.isFinishing() || activity.isDestroyed()) return;
        Intent i = new Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_SUBJECT, subject)
                .putExtra(Intent.EXTRA_TEXT, text);
        activity.startActivity(Intent.createChooser(i, activity.getString(R.string.share_status)));
    }
}
