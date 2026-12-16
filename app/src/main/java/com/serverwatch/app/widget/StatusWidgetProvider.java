package com.serverwatch.app.widget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

import androidx.core.content.ContextCompat;

import com.serverwatch.app.R;
import com.serverwatch.app.data.AppDatabase;
import com.serverwatch.app.data.Monitor;
import com.serverwatch.app.data.UptimeStats;
import com.serverwatch.app.monitor.NetworkUtils;
import com.serverwatch.app.monitor.WorkScheduler;
import com.serverwatch.app.ui.SplashActivity;
import com.serverwatch.app.util.AppExecutors;
import com.serverwatch.app.util.Formatters;
import com.serverwatch.app.util.Prefs;
import com.serverwatch.app.util.TimeUtils;

import java.util.List;

/** Home-screen widget: overall status, Up / Down / Paused counts and a refresh button. */
public class StatusWidgetProvider extends AppWidgetProvider {

    private static final String ACTION_REFRESH = "com.serverwatch.app.widget.REFRESH";

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        updateAll(context);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (ACTION_REFRESH.equals(intent.getAction())) {
            Context app = context.getApplicationContext();
            if (!Prefs.isLoggedIn(app)) return;
            if (NetworkUtils.isOnline(app)) {
                push(app, app.getString(R.string.widget_checking));
                WorkScheduler.checkNow(app, -1);
            } else {
                push(app, app.getString(R.string.widget_offline));
            }
        }
    }

    /** Rebuilds every placed widget from the database (safe to call from any thread). */
    public static void updateAll(Context c) {
        push(c.getApplicationContext(), null);
    }

    private static void push(Context app, String overrideSubline) {
        AppExecutors.io(() -> {
            AppWidgetManager mgr = AppWidgetManager.getInstance(app);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(app, StatusWidgetProvider.class));
            if (ids == null || ids.length == 0) return;
            mgr.updateAppWidget(ids, build(app, overrideSubline));
        });
    }

    private static RemoteViews build(Context c, String overrideSubline) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_status);

        PendingIntent open = PendingIntent.getActivity(c, 0, new Intent(c, SplashActivity.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        v.setOnClickPendingIntent(R.id.widgetRoot, open);
        Intent refresh = new Intent(c, StatusWidgetProvider.class).setAction(ACTION_REFRESH);
        v.setOnClickPendingIntent(R.id.widgetRefresh, PendingIntent.getBroadcast(c, 1, refresh,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));

        long userId = Prefs.getUserId(c);
        if (userId <= 0) {
            v.setTextViewText(R.id.widgetHeadline, c.getString(R.string.app_name));
            v.setTextViewText(R.id.widgetSubline, c.getString(R.string.widget_sign_in));
            setCounts(v, 0, 0, 0);
            v.setInt(R.id.widgetDot, "setColorFilter", ContextCompat.getColor(c, R.color.neutral));
            return v;
        }

        AppDatabase db = AppDatabase.get(c);
        List<Monitor> monitors = db.monitorDao().getAll(userId);
        int up = 0, down = 0, paused = 0;
        long last = 0;
        for (Monitor m : monitors) {
            if (!m.active) paused++;
            else if (m.status == Monitor.STATUS_DOWN) down++;
            else if (m.status == Monitor.STATUS_UP) up++;
            last = Math.max(last, m.lastCheckedAt);
        }
        setCounts(v, up, down, paused);

        String headline;
        int dot;
        if (monitors.isEmpty()) {
            headline = c.getString(R.string.headline_empty);
            dot = R.color.neutral;
        } else if (down > 0) {
            headline = c.getResources().getQuantityString(R.plurals.headline_down, down, down);
            dot = R.color.error;
        } else if (up > 0) {
            headline = c.getString(R.string.widget_all_up);
            dot = R.color.success;
        } else {
            headline = c.getString(R.string.headline_waiting);
            dot = R.color.warning;
        }
        v.setTextViewText(R.id.widgetHeadline, headline);
        v.setInt(R.id.widgetDot, "setColorFilter", ContextCompat.getColor(c, dot));

        String sub = overrideSubline;
        if (sub == null) {
            long now = System.currentTimeMillis();
            UptimeStats s = db.checkDao().getUserStats(userId, now - TimeUtils.DAY);
            String uptime = s == null ? "—" : Formatters.percent(s.percent());
            sub = last > 0
                    ? c.getString(R.string.widget_subline, Formatters.ago(last, now), uptime)
                    : c.getString(R.string.not_checked_yet);
        }
        v.setTextViewText(R.id.widgetSubline, sub);
        return v;
    }

    private static void setCounts(RemoteViews v, int up, int down, int paused) {
        v.setTextViewText(R.id.widgetUp, String.valueOf(up));
        v.setTextViewText(R.id.widgetDown, String.valueOf(down));
        v.setTextViewText(R.id.widgetPaused, String.valueOf(paused));
    }
}
