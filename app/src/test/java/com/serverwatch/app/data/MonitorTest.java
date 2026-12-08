package com.serverwatch.app.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class MonitorTest {

    private static final long MIN = 60_000L;

    @Test
    public void neverChecked_isDue() {
        Monitor m = new Monitor();
        assertTrue(m.isDue(System.currentTimeMillis()));
    }

    @Test
    public void dueAfterInterval_withTwoMinuteTolerance() {
        Monitor m = new Monitor();
        m.intervalMin = 30;
        long now = 100 * 60 * MIN;
        m.lastCheckedAt = now - 20 * MIN;
        assertFalse(m.isDue(now));
        m.lastCheckedAt = now - 29 * MIN;   // within tolerance
        assertTrue(m.isDue(now));
    }

    @Test
    public void pausedMonitor_isNeverDue() {
        Monitor m = new Monitor();
        m.active = false;
        assertFalse(m.isDue(System.currentTimeMillis()));
    }

    @Test
    public void target_dependsOnType() {
        Monitor m = new Monitor();
        m.url = "https://example.com";
        assertEquals("https://example.com", m.target());
        m.type = Monitor.TYPE_PORT;
        m.host = "db.example.com";
        m.port = 5432;
        assertEquals("db.example.com:5432", m.target());
    }

    @Test
    public void incidentDuration() {
        Incident i = new Incident();
        i.startedAt = 1_000;
        assertTrue(i.isOngoing());
        assertEquals(4_000, i.durationMs(5_000));
        i.resolvedAt = 3_000;
        assertFalse(i.isOngoing());
        assertEquals(2_000, i.durationMs(9_999));
    }
}
