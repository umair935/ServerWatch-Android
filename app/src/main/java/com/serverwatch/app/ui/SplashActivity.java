package com.serverwatch.app.ui;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.splashscreen.SplashScreen;

import com.serverwatch.app.ui.auth.LoginActivity;
import com.serverwatch.app.ui.main.MainActivity;
import com.serverwatch.app.ui.onboarding.OnboardingActivity;
import com.serverwatch.app.util.Prefs;

/**
 * Shows the system splash screen (core-splashscreen API) long enough for the logo
 * animation to play, then routes to Onboarding, Login or the Dashboard.
 */
@SuppressLint("CustomSplashScreen")
public class SplashActivity extends AppCompatActivity {

    private static final long MIN_SHOW_MS = 650;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        SplashScreen splash = SplashScreen.installSplashScreen(this);
        super.onCreate(savedInstanceState);
        final long start = SystemClock.uptimeMillis();
        splash.setKeepOnScreenCondition(() -> SystemClock.uptimeMillis() - start < MIN_SHOW_MS);
        splash.setOnExitAnimationListener(provider -> {
            View icon = provider.getIconView();
            icon.animate().scaleX(1.25f).scaleY(1.25f).alpha(0f).setDuration(250).start();
            provider.getView().animate().alpha(0f).setDuration(300)
                    .withEndAction(() -> {
                        provider.remove();
                        route();
                    }).start();
        });
        // Older Android versions have no exit animation; route once the splash is done.
        getWindow().getDecorView().postDelayed(() -> {
            if (!isFinishing()) route();
        }, MIN_SHOW_MS + 600);
    }

    private void route() {
        if (isFinishing()) return;
        Class<?> next;
        if (!Prefs.onboardingDone(this) && !Prefs.isLoggedIn(this)) next = OnboardingActivity.class;
        else if (Prefs.isLoggedIn(this)) next = MainActivity.class;
        else next = LoginActivity.class;
        startActivity(new Intent(this, next));
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        finish();
    }
}
