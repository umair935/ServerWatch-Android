package com.serverwatch.app.util;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;

/** Session and user preferences stored in SharedPreferences. */
public final class Prefs {

    private static final String FILE = "serverwatch_prefs";
    private static final String KEY_USER_ID = "user_id";
    private static final String KEY_THEME = "theme_mode";
    private static final String KEY_ALERTS = "alerts_enabled";
    private static final String KEY_BACKGROUND = "background_checks";
    private static final String KEY_RETENTION = "retention_days";
    private static final String KEY_ASKED_NOTIF = "asked_notification_permission";

    private Prefs() { }

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    // ---- Session ----
    public static long getUserId(Context c) { return sp(c).getLong(KEY_USER_ID, -1); }
    public static boolean isLoggedIn(Context c) { return getUserId(c) > 0; }
    public static void setUserId(Context c, long id) { sp(c).edit().putLong(KEY_USER_ID, id).commit(); }
    public static void clearSession(Context c) { sp(c).edit().remove(KEY_USER_ID).commit(); }

    // ---- Settings ----
    public static int getThemeMode(Context c) {
        return sp(c).getInt(KEY_THEME, AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
    }
    public static void setThemeMode(Context c, int mode) { sp(c).edit().putInt(KEY_THEME, mode).apply(); }

    /** Show down / recovered / SSL notifications. */
    public static boolean alertsEnabled(Context c) { return sp(c).getBoolean(KEY_ALERTS, true); }
    public static void setAlertsEnabled(Context c, boolean on) { sp(c).edit().putBoolean(KEY_ALERTS, on).apply(); }

    /** Run checks in the background with WorkManager. */
    public static boolean backgroundEnabled(Context c) { return sp(c).getBoolean(KEY_BACKGROUND, true); }
    public static void setBackgroundEnabled(Context c, boolean on) { sp(c).edit().putBoolean(KEY_BACKGROUND, on).apply(); }

    /** How many days of check history to keep. */
    public static int getRetentionDays(Context c) { return sp(c).getInt(KEY_RETENTION, 30); }
    public static void setRetentionDays(Context c, int days) { sp(c).edit().putInt(KEY_RETENTION, days).apply(); }

    public static boolean askedNotificationPermission(Context c) { return sp(c).getBoolean(KEY_ASKED_NOTIF, false); }
    public static void setAskedNotificationPermission(Context c) { sp(c).edit().putBoolean(KEY_ASKED_NOTIF, true).apply(); }
}
