package com.serverwatch.app.monitor;

import android.content.Context;

import androidx.work.Constraints;
import androidx.work.Data;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import com.serverwatch.app.util.Prefs;

import java.util.concurrent.TimeUnit;

/** Books the periodic background check, and one-off checks. WorkManager keeps them across reboots. */
public final class WorkScheduler {

    private static final String WORK_NAME = "serverwatch_periodic_checks";
    private static final String NOW_NAME = "serverwatch_check_now";
    public static final int MIN_INTERVAL_MIN = 15; // Android's minimum for periodic work

    private WorkScheduler() { }

    private static Constraints online() {
        return new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build();
    }

    public static void schedule(Context c) {
        if (!Prefs.isLoggedIn(c) || !Prefs.backgroundEnabled(c)) {
            cancel(c);
            return;
        }
        PeriodicWorkRequest request = new PeriodicWorkRequest.Builder(
                CheckWorker.class, MIN_INTERVAL_MIN, TimeUnit.MINUTES)
                .setConstraints(online())
                .build();
        WorkManager.getInstance(c.getApplicationContext())
                .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request);
    }

    /**
     * Checks one monitor (monitorId &gt; 0) or every active monitor (monitorId &lt;= 0) as soon as
     * the phone is online. Used by notification actions and the home-screen widget, which can
     * fire while the app is closed.
     */
    public static void checkNow(Context c, long monitorId) {
        Data input = new Data.Builder()
                .putBoolean(CheckWorker.KEY_FORCE, true)
                .putLong(CheckWorker.KEY_MONITOR_ID, monitorId)
                .build();
        OneTimeWorkRequest request = new OneTimeWorkRequest.Builder(CheckWorker.class)
                .setInputData(input)
                .setConstraints(online())
                .build();
        WorkManager.getInstance(c.getApplicationContext())
                .enqueueUniqueWork(NOW_NAME + (monitorId > 0 ? "_" + monitorId : "_all"),
                        ExistingWorkPolicy.REPLACE, request);
    }

    public static void cancel(Context c) {
        WorkManager.getInstance(c.getApplicationContext()).cancelUniqueWork(WORK_NAME);
    }
}
