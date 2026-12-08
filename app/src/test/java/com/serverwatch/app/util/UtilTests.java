package com.serverwatch.app.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class UtilTests {

    // ---- UrlUtils ----
    @Test
    public void normalizeUrl_addsHttpsOnlyWhenMissing() {
        assertEquals("https://example.com", UrlUtils.normalizeUrl("  example.com "));
        assertEquals("http://example.com", UrlUtils.normalizeUrl("http://example.com"));
        assertEquals("https://api.example.com/health", UrlUtils.normalizeUrl("https://api.example.com/health"));
    }

    @Test
    public void validHttpUrls() {
        assertTrue(UrlUtils.isValidHttpUrl("https://example.com"));
        assertTrue(UrlUtils.isValidHttpUrl("http://192.168.1.10:8080/status"));
        assertFalse(UrlUtils.isValidHttpUrl("ftp://example.com"));
        assertFalse(UrlUtils.isValidHttpUrl("https://"));
        assertFalse(UrlUtils.isValidHttpUrl("https://exa mple.com"));
    }

    @Test
    public void hostsAndPorts() {
        assertTrue(UrlUtils.isValidHost("db.example.com"));
        assertTrue(UrlUtils.isValidHost("10.0.0.5"));
        assertTrue(UrlUtils.isValidHost("localhost"));
        assertFalse(UrlUtils.isValidHost("300.1.1.1"));
        assertFalse(UrlUtils.isValidHost("bad_host!"));
        assertTrue(UrlUtils.isValidPort(443));
        assertFalse(UrlUtils.isValidPort(0));
        assertFalse(UrlUtils.isValidPort(70000));
    }

    // ---- Formatters ----
    @Test
    public void durations() {
        assertEquals("45s", Formatters.duration(45_000));
        assertEquals("12m", Formatters.duration(12 * 60_000));
        assertEquals("3h 5m", Formatters.duration((3 * 60 + 5) * 60_000L));
        assertEquals("2h", Formatters.duration(2 * 3_600_000L));
        assertEquals("2d 4h", Formatters.duration((2 * 24 + 4) * 3_600_000L));
    }

    @Test
    public void ago() {
        long now = 10_000_000L;
        assertEquals("just now", Formatters.ago(now - 30_000, now));
        assertEquals("5m ago", Formatters.ago(now - 5 * 60_000, now));
        assertEquals("never", Formatters.ago(0, now));
    }

    @Test
    public void uptimePercentages() {
        assertEquals(-1, Formatters.uptimePercent(0, 0), 0.0001);
        assertEquals("—", Formatters.percent(-1));
        assertEquals("100%", Formatters.percent(Formatters.uptimePercent(96, 96)));
        assertEquals("87.5%", Formatters.percent(87.5));
        assertEquals("50%", Formatters.percent(50));
        // 9999/10000 must not be rounded up to 100%
        assertEquals("99.99%", Formatters.percent(Formatters.uptimePercent(9999, 10000)));
    }

    @Test
    public void responseTimes() {
        assertEquals("245 ms", Formatters.responseTime(245));
        assertEquals("1.5 s", Formatters.responseTime(1500));
        assertEquals("—", Formatters.responseTime(-1));
    }

    // ---- CsvBuilder ----
    @Test
    public void csvEscaping() {
        assertEquals("plain", CsvBuilder.escape("plain"));
        assertEquals("\"a,b\"", CsvBuilder.escape("a,b"));
        assertEquals("\"say \"\"hi\"\"\"", CsvBuilder.escape("say \"hi\""));
        assertEquals("'=SUM(A1)", CsvBuilder.escape("=SUM(A1)")); // formula injection blocked
        assertEquals("-1", CsvBuilder.escape("-1"));              // numbers untouched
        assertEquals("a,1\r\n", new CsvBuilder().row("a", 1).toString());
    }

    // ---- Validator ----
    @Test
    public void passwords() {
        assertTrue(Validator.isStrongPassword("uptime2026"));
        assertFalse(Validator.isStrongPassword("short1"));
        assertFalse(Validator.isStrongPassword("onlyletters"));
        assertEquals(-1, Validator.parseIntOrNeg("abc"));
        assertEquals(8080, Validator.parseIntOrNeg(" 8080 "));
    }
}
