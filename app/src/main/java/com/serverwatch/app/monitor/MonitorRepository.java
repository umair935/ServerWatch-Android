package com.serverwatch.app.monitor;

import android.content.Context;

import com.serverwatch.app.data.AppDatabase;
import com.serverwatch.app.data.CheckResult;
import com.serverwatch.app.data.Incident;
import com.serverwatch.app.data.Monitor;
import com.serverwatch.app.util.TimeUtils;
import com.serverwatch.app.widget.StatusWidgetProvider;

/**
 * Runs a check and records the result: saves the check, updates the monitor,
 * opens/closes incidents and raises notifications on state changes.
 * Background thread only.
 */
public final class MonitorRepository {

    /** Warn when the certificate expires within this many days. */
    public static final int SSL_WARN_DAYS = 14;
    private static final Object LOCK = new Object();

    private MonitorRepository() { }

    public static CheckOutcome runCheck(Context ctx, long monitorId) {
        Monitor m = AppDatabase.get(ctx).monitorDao().getById(monitorId);
        if (m == null) return null;
        return runCheck(ctx, m);
    }

    public static CheckOutcome runCheck(Context ctx, Monitor snapshot) {
        CheckOutcome outcome = MonitorChecker.check(snapshot);
        if (!outcome.up) {
            // Confirm a failure once before reporting it, to avoid alerts for a single blip.
            sleepQuietly(3000);
            CheckOutcome retry = MonitorChecker.check(snapshot);
            if (retry.up) outcome = retry;
        }
        record(ctx, snapshot.id, outcome);
        return outcome;
    }

    private static void record(Context ctx, long monitorId, CheckOutcome o) {
        AppDatabase db = AppDatabase.get(ctx);
        long now = System.currentTimeMillis();
        final int[] transition = {0};         // 0 none, 1 went down, 2 recovered
        final long[] downtime = {0};
        final Monitor[] result = {null};
        final boolean[] warnSsl = {false};

        synchronized (LOCK) {
            db.runInTransaction(() -> {
                Monitor m = db.monitorDao().getById(monitorId); // fresh copy
                if (m == null) return;

                CheckResult c = new CheckResult();
                c.monitorId = m.id;
                c.checkedAt = now;
                c.up = o.up;
                c.responseMs = o.responseMs;
                c.statusCode = o.statusCode;
                c.message = o.message;
                db.checkDao().insert(c);

                int newStatus = o.up ? Monitor.STATUS_UP : Monitor.STATUS_DOWN;
                if (newStatus != m.status) {
                    if (newStatus == Monitor.STATUS_DOWN) {
                        Incident inc = new Incident();
                        inc.monitorId = m.id;
                        inc.userId = m.userId;
                        inc.monitorName = m.name;
                        inc.startedAt = now;
                        inc.reason = o.message;
                        db.incidentDao().insert(inc);
                        transition[0] = 1;
                    } else if (m.status == Monitor.STATUS_DOWN) {
                        Incident inc = db.incidentDao().getOngoing(m.id);
                        if (inc != null) {
                            inc.resolvedAt = now;
                            db.incidentDao().update(inc);
                            downtime[0] = now - inc.startedAt;
                        } else {
                            downtime[0] = now - m.statusSince;
                        }
                        transition[0] = 2;
                    }
                    m.status = newStatus;
                    m.statusSince = now;
                }

                m.lastCheckedAt = now;
                m.lastResponseMs = o.responseMs;
                m.lastStatusCode = o.statusCode;
                m.lastMessage = o.message;
                if (o.sslExpiresAt > 0) m.sslExpiresAt = o.sslExpiresAt;

                if (m.sslExpiresAt > 0
                        && m.sslExpiresAt - now <= SSL_WARN_DAYS * TimeUtils.DAY
                        && now - m.sslWarnedAt > TimeUtils.DAY) {
                    m.sslWarnedAt = now;
                    warnSsl[0] = true;
                }
                db.monitorDao().update(m);
                result[0] = m;
            });
        }

        Monitor m = result[0];
        StatusWidgetProvider.updateAll(ctx);
        if (m == null || !m.notify) return;
        if (transition[0] == 1) NotificationHelper.showDown(ctx, m, o.message);
        else if (transition[0] == 2) NotificationHelper.showRecovered(ctx, m, downtime[0]);
        if (warnSsl[0]) NotificationHelper.showSslWarning(ctx, m);
    }

    /** Deletes a monitor together with its checks and incidents. */
    public static void deleteMonitor(Context ctx, Monitor m) {
        AppDatabase db = AppDatabase.get(ctx);
        db.runInTransaction(() -> {
            db.checkDao().deleteForMonitor(m.id);
            db.incidentDao().deleteForMonitor(m.id);
            db.monitorDao().delete(m);
        });
        NotificationHelper.cancelFor(ctx, m.id);
    }

    private static void sleepQuietly(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
