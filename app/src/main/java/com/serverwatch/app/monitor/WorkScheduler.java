package com.serverwatch.app.monitor;

import android.content.Context;

import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import com.serverwatch.app.util.Prefs;

import java.util.concurrent.TimeUnit;

/** Books the periodic background check. WorkManager keeps it across reboots. */
public final class WorkScheduler {

    private static final String WORK_NAME = "serverwatch_periodic_checks";
    public static final int MIN_INTERVAL_MIN = 15; // Android's minimum for periodic work

    private WorkScheduler() { }

    public static void schedule(Context c) {
        if (!Prefs.isLoggedIn(c) || !Prefs.backgroundEnabled(c)) {
            cancel(c);
            return;
        }
        Constraints constraints = new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build();
        PeriodicWorkRequest request = new PeriodicWorkRequest.Builder(
                CheckWorker.class, MIN_INTERVAL_MIN, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build();
        WorkManager.getInstance(c.getApplicationContext())
                .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request);
    }

    public static void cancel(Context c) {
        WorkManager.getInstance(c.getApplicationContext()).cancelUniqueWork(WORK_NAME);
    }
}
