package com.serverwatch.app;

import android.app.Application;

import androidx.appcompat.app.AppCompatDelegate;

import com.serverwatch.app.monitor.NotificationHelper;
import com.serverwatch.app.monitor.WorkScheduler;
import com.serverwatch.app.util.Prefs;

public class ServerWatchApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        AppCompatDelegate.setDefaultNightMode(Prefs.getThemeMode(this));
        NotificationHelper.createChannels(this);
        if (Prefs.isLoggedIn(this)) WorkScheduler.schedule(this);
    }
}
