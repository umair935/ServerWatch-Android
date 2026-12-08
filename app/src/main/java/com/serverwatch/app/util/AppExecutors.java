package com.serverwatch.app.util;

import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Background threads: one for the database, a small pool for network checks. */
public final class AppExecutors {

    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private static final ExecutorService NETWORK = Executors.newFixedThreadPool(4);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private AppExecutors() { }

    public static void io(Runnable r) { IO.execute(r); }

    public static void network(Runnable r) { NETWORK.execute(r); }

    public static void main(Runnable r) { MAIN.post(r); }
}
