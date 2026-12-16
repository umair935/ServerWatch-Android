package com.serverwatch.app.monitor;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.serverwatch.app.data.AppDatabase;
import com.serverwatch.app.data.Monitor;
import com.serverwatch.app.util.Prefs;
import com.serverwatch.app.util.TimeUtils;
import com.serverwatch.app.widget.StatusWidgetProvider;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Checks monitors in the background. The periodic run checks every monitor that is due;
 * a one-time run (from a notification, the widget or "Check all") can force one or all.
 * Up to {@link #PARALLEL} checks run at the same time so 100 monitors finish well inside
 * Android's 10-minute limit for a background job.
 */
public class CheckWorker extends Worker {

    static final String KEY_MONITOR_ID = "monitor_id";
    static final String KEY_FORCE = "force";
    static final int PARALLEL = 6;

    public CheckWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    @NonNull
    @Override
    public Result doWork() {
        Context ctx = getApplicationContext();
        long userId = Prefs.getUserId(ctx);
        if (userId <= 0) return Result.success();
        boolean force = getInputData().getBoolean(KEY_FORCE, false);
        long onlyId = getInputData().getLong(KEY_MONITOR_ID, -1);
        if (!force && !Prefs.backgroundEnabled(ctx)) return Result.success();
        if (!NetworkUtils.isOnline(ctx)) return Result.success(); // never report "down" while offline

        AppDatabase db = AppDatabase.get(ctx);
        long now = System.currentTimeMillis();
        List<Monitor> due = new ArrayList<>();
        for (Monitor m : db.monitorDao().getActive(userId)) {
            if (onlyId > 0 && m.id != onlyId) continue;
            if (force || m.isDue(now)) due.add(m);
        }

        if (!due.isEmpty()) {
            ExecutorService pool = Executors.newFixedThreadPool(Math.min(PARALLEL, due.size()));
            for (Monitor m : due) {
                pool.execute(() -> {
                    if (isStopped()) return;
                    try {
                        MonitorRepository.runCheck(ctx, m);
                    } catch (Exception ignored) {
                        // One bad monitor must not stop the others.
                    }
                });
            }
            pool.shutdown();
            try {
                pool.awaitTermination(9, TimeUnit.MINUTES);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            pool.shutdownNow();
        }

        db.checkDao().deleteOlderThan(now - Prefs.getRetentionDays(ctx) * TimeUtils.DAY);
        StatusWidgetProvider.updateAll(ctx);
        return Result.success();
    }
}
