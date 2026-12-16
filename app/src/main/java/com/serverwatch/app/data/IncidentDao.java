package com.serverwatch.app.data;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import java.util.List;

@Dao
public interface IncidentDao {

    @Insert
    long insert(Incident incident);

    @Update
    void update(Incident incident);

    /** Ongoing incidents first, newest first. */
    @Query("SELECT * FROM incidents WHERE userId = :userId "
            + "ORDER BY CASE WHEN resolvedAt = 0 THEN 0 ELSE 1 END, startedAt DESC LIMIT 500")
    LiveData<List<Incident>> observeAll(long userId);

    @Query("SELECT * FROM incidents WHERE monitorId = :monitorId ORDER BY startedAt DESC LIMIT :limit")
    LiveData<List<Incident>> observeForMonitor(long monitorId, int limit);

    @Query("SELECT * FROM incidents WHERE monitorId = :monitorId AND resolvedAt = 0 ORDER BY startedAt DESC LIMIT 1")
    Incident getOngoing(long monitorId);

    @Query("SELECT * FROM incidents WHERE userId = :userId ORDER BY startedAt")
    List<Incident> getAllForUser(long userId);

    @Query("SELECT COUNT(*) FROM incidents WHERE userId = :userId AND resolvedAt = 0")
    LiveData<Integer> observeOngoingCount(long userId);

    @Query("SELECT COUNT(*) FROM incidents WHERE monitorId = :monitorId AND startedAt >= :since")
    int countSince(long monitorId, long since);

    @Query("DELETE FROM incidents WHERE monitorId = :monitorId")
    void deleteForMonitor(long monitorId);

    @Query("DELETE FROM incidents WHERE userId = :userId")
    void deleteAllForUser(long userId);
}
