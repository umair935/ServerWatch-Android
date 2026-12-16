package com.serverwatch.app.data;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;

import java.util.List;

@Dao
public interface CheckDao {

    @Insert
    long insert(CheckResult check);

    @Query("SELECT * FROM checks WHERE monitorId = :monitorId ORDER BY checkedAt DESC LIMIT :limit")
    LiveData<List<CheckResult>> observeRecent(long monitorId, int limit);

    /** Checks since a time, newest first (for the 24h / 7d / 30d chart). */
    @Query("SELECT * FROM checks WHERE monitorId = :monitorId AND checkedAt >= :since ORDER BY checkedAt DESC LIMIT 2000")
    LiveData<List<CheckResult>> observeSince(long monitorId, long since);

    /** One row per local day since :start (day = 0 is the first day). */
    @Query("SELECT CAST((checkedAt - :start) / 86400000 AS INTEGER) AS day, COUNT(*) AS total, "
            + "SUM(CASE WHEN up = 1 THEN 1 ELSE 0 END) AS upCount "
            + "FROM checks WHERE monitorId = :monitorId AND checkedAt >= :start GROUP BY day ORDER BY day")
    LiveData<List<DayStat>> observeDaily(long monitorId, long start);

    @Query("SELECT COUNT(*) AS total, SUM(CASE WHEN up = 1 THEN 1 ELSE 0 END) AS upCount, "
            + "AVG(CASE WHEN up = 1 THEN responseMs END) AS avgMs "
            + "FROM checks WHERE monitorId = :monitorId AND checkedAt >= :since")
    UptimeStats getStats(long monitorId, long since);

    @Query("SELECT COUNT(*) AS total, SUM(CASE WHEN up = 1 THEN 1 ELSE 0 END) AS upCount, "
            + "AVG(CASE WHEN up = 1 THEN responseMs END) AS avgMs "
            + "FROM checks WHERE monitorId = :monitorId AND checkedAt >= :since")
    LiveData<UptimeStats> observeStats(long monitorId, long since);

    @Query("SELECT COUNT(*) AS total, SUM(CASE WHEN c.up = 1 THEN 1 ELSE 0 END) AS upCount, "
            + "AVG(CASE WHEN c.up = 1 THEN c.responseMs END) AS avgMs "
            + "FROM checks c INNER JOIN monitors m ON c.monitorId = m.id "
            + "WHERE m.userId = :userId AND c.checkedAt >= :since")
    LiveData<UptimeStats> observeUserStats(long userId, long since);

    @Query("SELECT COUNT(*) AS total, SUM(CASE WHEN c.up = 1 THEN 1 ELSE 0 END) AS upCount, "
            + "AVG(CASE WHEN c.up = 1 THEN c.responseMs END) AS avgMs "
            + "FROM checks c INNER JOIN monitors m ON c.monitorId = m.id "
            + "WHERE m.userId = :userId AND c.checkedAt >= :since")
    UptimeStats getUserStats(long userId, long since);

    @Query("SELECT c.* FROM checks c INNER JOIN monitors m ON c.monitorId = m.id "
            + "WHERE m.userId = :userId ORDER BY c.monitorId, c.checkedAt")
    List<CheckResult> getAllForUser(long userId);

    @Query("DELETE FROM checks WHERE monitorId = :monitorId")
    void deleteForMonitor(long monitorId);

    @Query("DELETE FROM checks WHERE checkedAt < :cutoff")
    void deleteOlderThan(long cutoff);

    @Query("DELETE FROM checks WHERE monitorId IN (SELECT id FROM monitors WHERE userId = :userId)")
    void deleteAllForUser(long userId);
}
