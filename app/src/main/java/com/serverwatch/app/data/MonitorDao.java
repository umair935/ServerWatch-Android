package com.serverwatch.app.data;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import java.util.List;

@Dao
public interface MonitorDao {

    @Insert
    long insert(Monitor monitor);

    @Update
    void update(Monitor monitor);

    @Delete
    void delete(Monitor monitor);

    /** Down monitors first, then pending, up, and finally paused. */
    @Query("SELECT * FROM monitors WHERE userId = :userId "
            + "ORDER BY active DESC, CASE status WHEN 2 THEN 0 WHEN 0 THEN 1 ELSE 2 END, name COLLATE NOCASE")
    LiveData<List<Monitor>> observeAll(long userId);

    @Query("SELECT * FROM monitors WHERE id = :id")
    LiveData<Monitor> observe(long id);

    @Query("SELECT * FROM monitors WHERE id = :id")
    Monitor getById(long id);

    @Query("SELECT * FROM monitors WHERE userId = :userId ORDER BY name COLLATE NOCASE")
    List<Monitor> getAll(long userId);

    @Query("SELECT * FROM monitors WHERE userId = :userId AND active = 1")
    List<Monitor> getActive(long userId);

    @Query("SELECT COUNT(*) FROM monitors WHERE userId = :userId")
    int count(long userId);

    @Query("SELECT DISTINCT groupName FROM monitors WHERE userId = :userId AND groupName IS NOT NULL "
            + "AND TRIM(groupName) != '' ORDER BY groupName COLLATE NOCASE")
    List<String> getGroups(long userId);

    @Query("SELECT DISTINCT groupName FROM monitors WHERE userId = :userId AND groupName IS NOT NULL "
            + "AND TRIM(groupName) != '' ORDER BY groupName COLLATE NOCASE")
    LiveData<List<String>> observeGroups(long userId);

    @Query("DELETE FROM monitors WHERE userId = :userId")
    void deleteAllForUser(long userId);
}
