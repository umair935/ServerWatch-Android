package com.serverwatch.app.ui;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.splashscreen.SplashScreen;

import com.serverwatch.app.ui.auth.LoginActivity;
import com.serverwatch.app.ui.main.MainActivity;
import com.serverwatch.app.util.Prefs;

/** Shows the splash screen and routes to Login or Home. */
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
