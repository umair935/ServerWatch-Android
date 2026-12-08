package com.serverwatch.app.ui;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.splashscreen.SplashScreen;

import com.serverwatch.app.ui.auth.LoginActivity;
import com.serverwatch.app.ui.main.MainActivity;
import com.serverwatch.app.util.Prefs;

/** Shows the system splash screen (core-splashscreen API) and routes to Login or Home. */
@SuppressLint("CustomSplashScreen")
public class SplashActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        SplashScreen.installSplashScreen(this);
        super.onCreate(savedInstanceState);
        Class<?> next = Prefs.isLoggedIn(this) ? MainActivity.class : LoginActivity.class;
        startActivity(new Intent(this, next));
        finish();
    }
}
