package com.serverwatch.app.util;

import android.content.Context;

import java.util.Date;

/** Date/time formatting that follows the phone's locale and 12/24-hour setting. */
public final class TimeUtils {

    public static final long MINUTE = 60_000L;
    public static final long HOUR = 60 * MINUTE;
    public static final long DAY = 24 * HOUR;

    private TimeUtils() { }

    public static String formatTime(Context ctx, long millis) {
        return android.text.format.DateFormat.getTimeFormat(ctx).format(new Date(millis));
    }

    public static String formatDate(long millis) {
        return java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(new Date(millis));
    }

    public static String formatDateTime(Context ctx, long millis) {
        return formatDate(millis) + ", " + formatTime(ctx, millis);
    }
}
