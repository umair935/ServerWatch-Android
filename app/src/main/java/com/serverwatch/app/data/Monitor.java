package com.serverwatch.app.data;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/** A website, API or server the user wants to keep an eye on. */
@Entity(tableName = "monitors",
        foreignKeys = @ForeignKey(entity = User.class, parentColumns = "id",
                childColumns = "userId", onDelete = ForeignKey.CASCADE),
        indices = {@Index("userId")})
public class Monitor {

    public static final int TYPE_HTTP = 0;     // status code 200–399 = up
    public static final int TYPE_KEYWORD = 1;  // status OK and page contains a keyword
    public static final int TYPE_PORT = 2;     // TCP connection to host:port succeeds

    public static final int STATUS_PENDING = 0;
    public static final int STATUS_UP = 1;
    public static final int STATUS_DOWN = 2;

    @PrimaryKey(autoGenerate = true)
    public long id;

    public long userId;

    @NonNull
    public String name = "";

    public int type = TYPE_HTTP;

    /** For HTTP / keyword monitors. */
    public String url;

    /** For TCP port monitors. */
    public String host;

    public int port;

    /** For keyword monitors. */
    public String keyword;

    /** Minutes between checks (15 minimum, the WorkManager limit). */
    public int intervalMin = 15;

    public int timeoutSec = 10;

    /** false = paused. */
    public boolean active = true;

    /** Send down / recovered notifications for this monitor. */
    public boolean notify = true;

    public int status = STATUS_PENDING;

    /** When the current status began (for "up for 3h" / "down for 5m"). */
    public long statusSince;

    public long lastCheckedAt;

    /** -1 when unknown. */
    public long lastResponseMs = -1;

    public int lastStatusCode;

    public String lastMessage;

    /** HTTPS certificate expiry time, or 0 when unknown / not HTTPS. */
    public long sslExpiresAt;

    /** Last time an SSL-expiry warning was shown (to avoid repeating it). */
    public long sslWarnedAt;

    public long createdAt;

    /** Optional group / tag, e.g. "Client A" or "Production". Added in database version 2. */
    public String groupName;

    /** Most monitors one account can have, so a background run always finishes in time. */
    public static final int MAX_MONITORS = 100;

    public boolean hasGroup() {
        return groupName != null && !groupName.trim().isEmpty();
    }

    /** URL, or host:port for TCP monitors. */
    public String target() {
        if (type == TYPE_PORT) return host + ":" + port;
        return url == null ? "" : url;
    }

    public boolean isDue(long now) {
        if (!active) return false;
        if (lastCheckedAt <= 0) return true;
        // 2-minute tolerance because periodic background work does not run to the exact minute.
        return now - lastCheckedAt >= intervalMin * 60_000L - 120_000L;
    }
}
