package com.serverwatch.app.data;

import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/** The result of one check of a monitor. */
@Entity(tableName = "checks",
        foreignKeys = @ForeignKey(entity = Monitor.class, parentColumns = "id",
                childColumns = "monitorId", onDelete = ForeignKey.CASCADE),
        indices = {@Index(value = {"monitorId", "checkedAt"})})
public class CheckResult {

    @PrimaryKey(autoGenerate = true)
    public long id;

    public long monitorId;

    public long checkedAt;

    public boolean up;

    /** -1 when the request failed before a response. */
    public long responseMs = -1;

    /** HTTP status code, or 0 for TCP / failed requests. */
    public int statusCode;

    public String message;
}
