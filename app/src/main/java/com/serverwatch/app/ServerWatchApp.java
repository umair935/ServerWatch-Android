package com.serverwatch.app;

import android.app.Application;

import androidx.appcompat.app.AppCompatDelegate;

import com.google.android.material.color.DynamicColors;
import com.google.android.material.color.DynamicColorsOptions;
import com.serverwatch.app.ui.lock.AppLock;

import com.serverwatch.app.monitor.NotificationHelper;
import com.serverwatch.app.monitor.WorkScheduler;
import com.serverwatch.app.util.Prefs;

public class ServerWatchApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        AppCompatDelegate.setDefaultNightMode(Prefs.getThemeMode(this));
        // Material You: wallpaper-based colours on Android 12+, unless turned off in Settings.
        DynamicColors.applyToActivitiesIfAvailable(this, new DynamicColorsOptions.Builder()
                .setPrecondition((activity, theme) -> Prefs.dynamicColors(activity))
                .build());
        NotificationHelper.createChannels(this);
        AppLock.init(this);
        if (Prefs.isLoggedIn(this)) WorkScheduler.schedule(this);
    }
}
