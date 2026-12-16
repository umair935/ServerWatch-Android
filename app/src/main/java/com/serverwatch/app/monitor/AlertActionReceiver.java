package com.serverwatch.app.monitor;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import androidx.core.app.NotificationManagerCompat;

/** Handles the "Check again" button on an outage notification. */
public class AlertActionReceiver extends BroadcastReceiver {

    static final String ACTION_CHECK_AGAIN = "com.serverwatch.app.action.CHECK_AGAIN";
    private static final String EXTRA_ID = "monitor_id";

    static PendingIntent checkAgain(Context c, long monitorId) {
        Intent i = new Intent(c, AlertActionReceiver.class)
                .setAction(ACTION_CHECK_AGAIN)
                .setData(Uri.parse("serverwatch://monitor/" + monitorId))
                .putExtra(EXTRA_ID, monitorId);
        return PendingIntent.getBroadcast(c, 0, i,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        if (!ACTION_CHECK_AGAIN.equals(intent.getAction())) return;
        long id = intent.getLongExtra(EXTRA_ID, -1);
        if (id <= 0) return;
        NotificationManagerCompat.from(context).cancel(NotificationHelper.TAG_STATUS, (int) id);
        WorkScheduler.checkNow(context, id);
    }
}
