package com.serverwatch.app.data;

import android.content.Context;

import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

@Database(entities = {User.class, Monitor.class, CheckResult.class, Incident.class},
        version = 1, exportSchema = true)
public abstract class AppDatabase extends RoomDatabase {

    private static volatile AppDatabase instance;

    public abstract UserDao userDao();

    public abstract MonitorDao monitorDao();

    public abstract CheckDao checkDao();

    public abstract IncidentDao incidentDao();

    public static AppDatabase get(Context context) {
        if (instance == null) {
            synchronized (AppDatabase.class) {
                if (instance == null) {
                    instance = Room.databaseBuilder(context.getApplicationContext(),
                            AppDatabase.class, "serverwatch.db").build();
                }
            }
        }
        return instance;
    }
}
