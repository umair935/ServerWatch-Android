package com.serverwatch.app.ui.main;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.snackbar.Snackbar;
import com.serverwatch.app.R;
import com.serverwatch.app.monitor.WorkScheduler;
import com.serverwatch.app.ui.auth.LoginActivity;
import com.serverwatch.app.ui.dashboard.DashboardFragment;
import com.serverwatch.app.ui.incidents.IncidentsFragment;
import com.serverwatch.app.ui.monitors.MonitorsFragment;
import com.serverwatch.app.ui.profile.ProfileFragment;
import com.serverwatch.app.util.Prefs;
import com.serverwatch.app.util.UiUtils;

public class MainActivity extends AppCompatActivity {

    private MaterialToolbar toolbar;
    private BottomNavigationView nav;

    private final ActivityResultLauncher<String> notificationPermission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (!granted && nav != null) {
                    Snackbar.make(nav, R.string.notif_denied, Snackbar.LENGTH_LONG).setAnchorView(nav).show();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!Prefs.isLoggedIn(this)) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }
        setContentView(R.layout.activity_main);
        UiUtils.applySystemBarPadding(findViewById(R.id.root), true, false);

        toolbar = findViewById(R.id.toolbar);
        nav = findViewById(R.id.bottomNav);
        nav.setOnItemSelectedListener(item -> {
            showTab(item.getItemId());
            return true;
        });
        nav.setOnItemReselectedListener(item -> { /* stay */ });

        if (savedInstanceState == null) nav.setSelectedItemId(R.id.nav_dashboard);
        else toolbar.setTitle(titleFor(nav.getSelectedItemId()));

        WorkScheduler.schedule(this);
        maybeAskNotificationPermission();
    }

    private void showTab(int id) {
        Fragment f;
        if (id == R.id.nav_monitors) f = new MonitorsFragment();
        else if (id == R.id.nav_incidents) f = new IncidentsFragment();
        else if (id == R.id.nav_settings) f = new ProfileFragment();
        else f = new DashboardFragment();
        getSupportFragmentManager().beginTransaction()
                .setReorderingAllowed(true)
                .replace(R.id.container, f)
                .commit();
        toolbar.setTitle(titleFor(id));
    }

    private int titleFor(int id) {
        if (id == R.id.nav_monitors) return R.string.tab_monitors;
        if (id == R.id.nav_incidents) return R.string.tab_incidents;
        if (id == R.id.nav_settings) return R.string.tab_settings;
        return R.string.app_name;
    }

    /** Lets fragments switch tabs, e.g. "View all" on the dashboard. */
    public void selectTab(int id) {
        nav.setSelectedItemId(id);
    }

    private void maybeAskNotificationPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return;
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED) return;
        if (Prefs.askedNotificationPermission(this)) return;
        Prefs.setAskedNotificationPermission(this);
        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
    }
}
