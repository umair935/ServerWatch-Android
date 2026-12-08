package com.serverwatch.app.data;

import com.serverwatch.app.util.Formatters;

/** Aggregated check results for a time window (filled by Room queries). */
public class UptimeStats {

    public int total;

    /** Null when there are no rows. */
    public Integer upCount;

    /** Average response time of successful checks; null when none. */
    public Double avgMs;

    public double percent() {
        return Formatters.uptimePercent(upCount == null ? 0 : upCount, total);
    }

    public long avgResponseMs() {
        return avgMs == null ? -1 : Math.round(avgMs);
    }
}
