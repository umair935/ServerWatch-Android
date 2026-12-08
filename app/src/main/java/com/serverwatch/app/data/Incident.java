package com.serverwatch.app.data;

import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/** A period during which a monitor was down. */
@Entity(tableName = "incidents",
        foreignKeys = @ForeignKey(entity = Monitor.class, parentColumns = "id",
                childColumns = "monitorId", onDelete = ForeignKey.CASCADE),
        indices = {@Index("monitorId"), @Index("userId")})
public class Incident {

    @PrimaryKey(autoGenerate = true)
    public long id;

    public long monitorId;

    public long userId;

    public String monitorName;

    public long startedAt;

    /** 0 while the incident is still ongoing. */
    public long resolvedAt;

    /** Why the check failed, e.g. "503 Service Unavailable" or "Timed out". */
    public String reason;

    public boolean isOngoing() {
        return resolvedAt <= 0;
    }

    public long durationMs(long now) {
        return (isOngoing() ? now : resolvedAt) - startedAt;
    }
}
