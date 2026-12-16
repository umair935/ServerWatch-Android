package com.serverwatch.app.monitor;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.annotation.ColorRes;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.serverwatch.app.R;
import com.serverwatch.app.data.Monitor;
import com.serverwatch.app.ui.main.MainActivity;
import com.serverwatch.app.ui.monitors.MonitorDetailActivity;
import com.serverwatch.app.util.Formatters;
import com.serverwatch.app.util.Prefs;
import com.serverwatch.app.util.TimeUtils;

public final class NotificationHelper {

    public static final String CHANNEL_DOWN = "monitor_down";
    public static final String CHANNEL_UP = "monitor_recovered";
    public static final String CHANNEL_SSL = "ssl_expiry";
    static final String TAG_STATUS = "status";
    private static final String TAG_SSL = "ssl";

    private NotificationHelper() { }

    public static void createChannels(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm == null) return;
        NotificationChannel down = new NotificationChannel(CHANNEL_DOWN,
                c.getString(R.string.channel_down), NotificationManager.IMPORTANCE_HIGH);
        down.setDescription(c.getString(R.string.channel_down_desc));
        down.enableVibration(true);
        nm.createNotificationChannel(down);

        NotificationChannel up = new NotificationChannel(CHANNEL_UP,
                c.getString(R.string.channel_up), NotificationManager.IMPORTANCE_DEFAULT);
        up.setDescription(c.getString(R.string.channel_up_desc));
        nm.createNotificationChannel(up);

        NotificationChannel ssl = new NotificationChannel(CHANNEL_SSL,
                c.getString(R.string.channel_ssl), NotificationManager.IMPORTANCE_DEFAULT);
        ssl.setDescription(c.getString(R.string.channel_ssl_desc));
        nm.createNotificationChannel(ssl);
    }

    public static boolean canNotify(Context c) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return false;
        }
        return NotificationManagerCompat.from(c).areNotificationsEnabled();
    }

    public static void showDown(Context c, Monitor m, String reason) {
        post(c, CHANNEL_DOWN, TAG_STATUS, m, R.color.error,
                c.getString(R.string.notif_down_title, m.name),
                c.getString(R.string.notif_down_text, reason, TimeUtils.formatTime(c, System.currentTimeMillis())),
                NotificationCompat.PRIORITY_HIGH, true);
    }

    public static void showRecovered(Context c, Monitor m, long downtimeMs) {
        post(c, CHANNEL_UP, TAG_STATUS, m, R.color.success,
                c.getString(R.string.notif_up_title, m.name),
                c.getString(R.string.notif_up_text, Formatters.duration(downtimeMs)),
                NotificationCompat.PRIORITY_DEFAULT, false);
    }

    public static void showSslWarning(Context c, Monitor m) {
        long days = Math.max(0, (m.sslExpiresAt - System.currentTimeMillis()) / TimeUtils.DAY);
        String text = m.sslExpiresAt < System.currentTimeMillis()
                ? c.getString(R.string.notif_ssl_expired)
                : c.getResources().getQuantityString(R.plurals.notif_ssl_text, (int) days, (int) days,
                TimeUtils.formatDate(m.sslExpiresAt));
        post(c, CHANNEL_SSL, TAG_SSL, m, R.color.warning,
                c.getString(R.string.notif_ssl_title, m.name), text, NotificationCompat.PRIORITY_DEFAULT, false);
    }

    public static void cancelFor(Context c, long monitorId) {
        NotificationManagerCompat nm = NotificationManagerCompat.from(c);
        nm.cancel(TAG_STATUS, (int) monitorId);
        nm.cancel(TAG_SSL, (int) monitorId);
    }

    @SuppressLint("MissingPermission") // checked in canNotify()
    private static void post(Context c, String channel, String tag, Monitor m, @ColorRes int color,
                             String title, String text, int priority, boolean checkAgainAction) {
        if (!Prefs.alertsEnabled(c) || !canNotify(c)) return;

        Intent main = new Intent(c, MainActivity.class);
        Intent detail = new Intent(c, MonitorDetailActivity.class)
                .putExtra(MonitorDetailActivity.EXTRA_ID, m.id);
        PendingIntent pi = PendingIntent.getActivities(c, (int) m.id, new Intent[]{main, detail},
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        NotificationCompat.Builder b = new NotificationCompat.Builder(c, channel)
                .setSmallIcon(R.drawable.ic_stat_pulse)
                .setColor(ContextCompat.getColor(c, color))
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(text + "\n" + m.target()))
                .setPriority(priority)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .setAutoCancel(true)
                .setContentIntent(pi);
        if (checkAgainAction) {
            b.addAction(R.drawable.ic_refresh, c.getString(R.string.check_again),
                    AlertActionReceiver.checkAgain(c, m.id));
        }
        NotificationManagerCompat.from(c).notify(tag, (int) m.id, b.build());
    }
}
