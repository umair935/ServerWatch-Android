package com.serverwatch.app.data;

/** Checks for one day of the 30-day uptime bars (filled by Room). */
public class DayStat {

    /** Days since the start of the window (0 = oldest day). */
    public int day;

    public int total;

    public int upCount;
}
