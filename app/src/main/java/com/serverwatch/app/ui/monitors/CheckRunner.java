package com.serverwatch.app.ui.monitors;

import android.content.Context;
import android.widget.Toast;

import com.serverwatch.app.R;
import com.serverwatch.app.data.AppDatabase;
import com.serverwatch.app.data.Monitor;
import com.serverwatch.app.monitor.MonitorRepository;
import com.serverwatch.app.util.AppExecutors;
import com.serverwatch.app.util.Prefs;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/** Runs "Check all now" from the UI on the network thread pool and reports when done. */
public final class CheckRunner {

    private CheckRunner() { }

    public static void checkAll(Context context, Runnable onDone) {
        final Context app = context.getApplicationContext();
        AppExecutors.io(() -> {
            List<Monitor> active = AppDatabase.get(app).monitorDao().getActive(Prefs.getUserId(app));
            if (active.isEmpty()) {
                AppExecutors.main(onDone);
                return;
            }
            AtomicInteger remaining = new AtomicInteger(active.size());
            for (Monitor m : active) {
                AppExecutors.network(() -> {
                    try {
                        MonitorRepository.runCheck(app, m);
                    } finally {
                        if (remaining.decrementAndGet() == 0) {
                            AppExecutors.main(() -> {
                                Toast.makeText(app, R.string.checked_all, Toast.LENGTH_SHORT).show();
                                onDone.run();
                            });
                        }
                    }
                });
            }
        });
    }
}
