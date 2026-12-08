package com.serverwatch.app.monitor;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.serverwatch.app.data.AppDatabase;
import com.serverwatch.app.data.Monitor;
import com.serverwatch.app.util.Prefs;
import com.serverwatch.app.util.TimeUtils;

import java.util.List;

/** Runs every 15 minutes in the background and checks every monitor that is due. */
public class CheckWorker extends Worker {

    public CheckWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    @NonNull
    @Override
    public Result doWork() {
        Context ctx = getApplicationContext();
        long userId = Prefs.getUserId(ctx);
        if (userId <= 0 || !Prefs.backgroundEnabled(ctx)) return Result.success();
        if (!NetworkUtils.isOnline(ctx)) return Result.success(); // never report "down" while offline

        AppDatabase db = AppDatabase.get(ctx);
        long now = System.currentTimeMillis();
        List<Monitor> monitors = db.monitorDao().getActive(userId);
        for (Monitor m : monitors) {
            if (isStopped()) break;
            if (!m.isDue(now)) continue;
            try {
                MonitorRepository.runCheck(ctx, m);
            } catch (Exception ignored) {
                // One bad monitor must not stop the others.
            }
        }

        db.checkDao().deleteOlderThan(now - Prefs.getRetentionDays(ctx) * TimeUtils.DAY);
        return Result.success();
    }
}
