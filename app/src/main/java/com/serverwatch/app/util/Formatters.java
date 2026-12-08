package com.serverwatch.app.util;

import java.util.Locale;

/** Pure-Java helpers for durations and percentages (unit tested). */
public final class Formatters {

    private Formatters() { }

    /** 45s · 12m · 3h 5m · 2d 4h */
    public static String duration(long ms) {
        if (ms < 0) ms = 0;
        long s = ms / 1000;
        if (s < 60) return s + "s";
        long m = s / 60;
        if (m < 60) return m + "m";
        long h = m / 60;
        if (h < 24) return (m % 60 == 0) ? h + "h" : h + "h " + (m % 60) + "m";
        long d = h / 24;
        return (h % 24 == 0) ? d + "d" : d + "d " + (h % 24) + "h";
    }

    /** "just now", "5m ago", "2h ago" ... */
    public static String ago(long thenMs, long nowMs) {
        if (thenMs <= 0) return "never";
        long diff = nowMs - thenMs;
        if (diff < 60_000) return "just now";
        return duration(diff).split(" ")[0] + " ago";
    }

    /** Uptime as a percentage, or -1 when there are no checks yet. */
    public static double uptimePercent(int up, int total) {
        if (total <= 0) return -1;
        return up * 100.0 / total;
    }

    /** 100% · 99.95% · 87.5% · "—" for no data. Never rounds an imperfect score up to 100%. */
    public static String percent(double p) {
        if (p < 0) return "—";
        if (p >= 100.0) return "100%";
        double floored = Math.floor(p * 100) / 100.0;
        String s = String.format(Locale.US, "%.2f", floored);
        s = s.replaceAll("0+$", "").replaceAll("\\.$", "");
        return s + "%";
    }

    /** "245 ms", "1.2 s", or "—" when unknown. */
    public static String responseTime(long ms) {
        if (ms < 0) return "—";
        if (ms < 1000) return ms + " ms";
        return String.format(Locale.US, "%.1f s", ms / 1000.0);
    }
}
