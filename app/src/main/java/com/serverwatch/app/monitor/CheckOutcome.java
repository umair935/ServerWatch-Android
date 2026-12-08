package com.serverwatch.app.monitor;

/** What one network check found. Plain Java so it can be unit tested. */
public class CheckOutcome {

    public final boolean up;
    public final long responseMs;
    public final int statusCode;
    public final String message;
    /** HTTPS certificate expiry, or 0 when unknown. */
    public final long sslExpiresAt;

    public CheckOutcome(boolean up, long responseMs, int statusCode, String message, long sslExpiresAt) {
        this.up = up;
        this.responseMs = responseMs;
        this.statusCode = statusCode;
        this.message = message;
        this.sslExpiresAt = sslExpiresAt;
    }

    static CheckOutcome down(String message) {
        return new CheckOutcome(false, -1, 0, message, 0);
    }
}
