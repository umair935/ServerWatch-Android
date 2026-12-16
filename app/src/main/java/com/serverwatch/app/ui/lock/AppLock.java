package com.serverwatch.app.ui.lock;

import android.app.Application;
import android.content.Context;
import android.os.SystemClock;

import androidx.annotation.NonNull;
import androidx.biometric.BiometricManager;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.ProcessLifecycleOwner;

import com.serverwatch.app.util.Prefs;

/**
 * Remembers whether the user has unlocked the app. After the app has been in the
 * background for more than {@link #GRACE_MS}, it must be unlocked again.
 */
public final class AppLock implements DefaultLifecycleObserver {

    static final int AUTHENTICATORS = BiometricManager.Authenticators.BIOMETRIC_WEAK
            | BiometricManager.Authenticators.DEVICE_CREDENTIAL;
    private static final long GRACE_MS = 30_000;

    private static boolean unlocked;
    private static long backgroundAt;

    private AppLock() { }

    public static void init(Application app) {
        ProcessLifecycleOwner.get().getLifecycle().addObserver(new AppLock());
    }

    @Override
    public void onStop(@NonNull LifecycleOwner owner) {
        backgroundAt = SystemClock.elapsedRealtime();
    }

    /** Fingerprint, face or screen lock is set up on this phone. */
    public static boolean isAvailable(Context c) {
        return BiometricManager.from(c).canAuthenticate(AUTHENTICATORS) == BiometricManager.BIOMETRIC_SUCCESS;
    }

    public static boolean needsUnlock(Context c) {
        if (!Prefs.appLockEnabled(c) || !Prefs.isLoggedIn(c)) return false;
        if (!unlocked) return true;
        return backgroundAt > 0 && SystemClock.elapsedRealtime() - backgroundAt > GRACE_MS;
    }

    static void markUnlocked() {
        unlocked = true;
        backgroundAt = 0;
    }

    public static void reset() {
        unlocked = false;
    }
}
