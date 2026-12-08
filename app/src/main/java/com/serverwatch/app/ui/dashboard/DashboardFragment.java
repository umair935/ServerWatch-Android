package com.serverwatch.app.ui.dashboard;

import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.widget.NestedScrollView;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.serverwatch.app.R;
import com.serverwatch.app.data.AppDatabase;
import com.serverwatch.app.data.Monitor;
import com.serverwatch.app.data.UptimeStats;
import com.serverwatch.app.monitor.MonitorRepository;
import com.serverwatch.app.monitor.NetworkUtils;
import com.serverwatch.app.monitor.NotificationHelper;
import com.serverwatch.app.ui.monitors.AddEditMonitorActivity;
import com.serverwatch.app.ui.monitors.MonitorAdapter;
import com.serverwatch.app.ui.monitors.MonitorDetailActivity;
import com.serverwatch.app.util.AppExecutors;
import com.serverwatch.app.util.Formatters;
import com.serverwatch.app.util.Prefs;
import com.serverwatch.app.util.TimeUtils;
import com.serverwatch.app.util.UiUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/** Overall health: how many monitors are up/down, 24-hour uptime and the full list. */
public class DashboardFragment extends Fragment {

    private final List<Monitor> monitors = new ArrayList<>();

    private View header, emptyView, notifCard, listCard;
    private TextView tvHeadline, tvSubline, tvUp, tvDown, tvPaused, tvUptime, tvAvg, tvChecks;
    private MaterialButton btnCheckAll;
    private LinearProgressIndicator progress;
    private MonitorAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_dashboard, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        header = view.findViewById(R.id.header);
        emptyView = view.findViewById(R.id.emptyView);
        notifCard = view.findViewById(R.id.cardNotifications);
        listCard = view.findViewById(R.id.listSection);
        tvHeadline = view.findViewById(R.id.tvHeadline);
        tvSubline = view.findViewById(R.id.tvSubline);
        tvUp = view.findViewById(R.id.tvUpCount);
        tvDown = view.findViewById(R.id.tvDownCount);
        tvPaused = view.findViewById(R.id.tvPausedCount);
        tvUptime = view.findViewById(R.id.tvUptime24);
        tvAvg = view.findViewById(R.id.tvAvgResponse);
        tvChecks = view.findViewById(R.id.tvChecks24);
        btnCheckAll = view.findViewById(R.id.btnCheckAll);
        progress = view.findViewById(R.id.progress);

        adapter = new MonitorAdapter(m -> {
            Intent i = new Intent(requireContext(), MonitorDetailActivity.class);
            i.putExtra(MonitorDetailActivity.EXTRA_ID, m.id);
            startActivity(i);
        });
        RecyclerView rv = view.findViewById(R.id.recycler);
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        rv.setNestedScrollingEnabled(false);
        rv.setAdapter(adapter);

        ExtendedFloatingActionButton fab = view.findViewById(R.id.fabAdd);
        View.OnClickListener add = v -> startActivity(new Intent(requireContext(), AddEditMonitorActivity.class));
        fab.setOnClickListener(add);
        view.findViewById(R.id.btnEmptyAdd).setOnClickListener(add);
        NestedScrollView scroll = view.findViewById(R.id.scroll);
        scroll.setOnScrollChangeListener((NestedScrollView.OnScrollChangeListener)
                (v, x, y, oldX, oldY) -> {
                    if (y > oldY + 8) fab.shrink();
                    else if (y < oldY - 8) fab.extend();
                });

        btnCheckAll.setOnClickListener(v -> checkAll());
        view.findViewById(R.id.btnEnableNotif).setOnClickListener(v -> startActivity(
                new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, requireContext().getPackageName())));

        long userId = Prefs.getUserId(requireContext());
        AppDatabase db = AppDatabase.get(requireContext());
        db.monitorDao().observeAll(userId).observe(getViewLifecycleOwner(), list -> {
            monitors.clear();
            if (list != null) monitors.addAll(list);
            adapter.submit(monitors);
            renderSummary();
        });
        db.checkDao().observeUserStats(userId, System.currentTimeMillis() - TimeUtils.DAY)
                .observe(getViewLifecycleOwner(), this::renderStats);
    }

    @Override
    public void onResume() {
        super.onResume();
        notifCard.setVisibility(NotificationHelper.canNotify(requireContext()) ? View.GONE : View.VISIBLE);
        renderSummary(); // "last check 3m ago" moves with the clock
    }

    private void renderSummary() {
        if (!isAdded()) return;
        int up = 0, down = 0, paused = 0;
        long lastCheck = 0;
        for (Monitor m : monitors) {
            if (!m.active) paused++;
            else if (m.status == Monitor.STATUS_DOWN) down++;
            else if (m.status == Monitor.STATUS_UP) up++;
            lastCheck = Math.max(lastCheck, m.lastCheckedAt);
        }
        tvUp.setText(String.valueOf(up));
        tvDown.setText(String.valueOf(down));
        tvPaused.setText(String.valueOf(paused));

        boolean empty = monitors.isEmpty();
        emptyView.setVisibility(empty ? View.VISIBLE : View.GONE);
        listCard.setVisibility(empty ? View.GONE : View.VISIBLE);

        if (empty) {
            header.setBackgroundResource(R.drawable.bg_header);
            tvHeadline.setText(R.string.headline_empty);
            tvSubline.setText(R.string.subline_empty);
        } else if (down > 0) {
            header.setBackgroundResource(R.drawable.bg_header_down);
            tvHeadline.setText(getResources().getQuantityString(R.plurals.headline_down, down, down));
            tvSubline.setText(lastCheckText(lastCheck));
        } else if (up == 0) {
            header.setBackgroundResource(R.drawable.bg_header);
            tvHeadline.setText(R.string.headline_waiting);
            tvSubline.setText(lastCheckText(lastCheck));
        } else {
            header.setBackgroundResource(R.drawable.bg_header_up);
            tvHeadline.setText(R.string.headline_all_up);
            tvSubline.setText(lastCheckText(lastCheck));
        }
        btnCheckAll.setEnabled(monitors.size() - paused > 0 && progress.getVisibility() != View.VISIBLE);
    }

    private String lastCheckText(long lastCheck) {
        return lastCheck > 0
                ? getString(R.string.last_check, Formatters.ago(lastCheck, System.currentTimeMillis()))
                : getString(R.string.not_checked_yet);
    }

    private void renderStats(UptimeStats s) {
        if (s == null || !isAdded()) return;
        tvUptime.setText(Formatters.percent(s.percent()));
        tvAvg.setText(Formatters.responseTime(s.avgResponseMs()));
        tvChecks.setText(String.valueOf(s.total));
    }

    private void checkAll() {
        if (!NetworkUtils.isOnline(requireContext())) {
            Toast.makeText(requireContext(), R.string.offline, Toast.LENGTH_SHORT).show();
            return;
        }
        List<Long> ids = new ArrayList<>();
        for (Monitor m : monitors) if (m.active) ids.add(m.id);
        if (ids.isEmpty()) return;

        progress.setVisibility(View.VISIBLE);
        btnCheckAll.setEnabled(false);
        final android.content.Context app = requireContext().getApplicationContext();
        AtomicInteger remaining = new AtomicInteger(ids.size());
        for (long id : ids) {
            AppExecutors.network(() -> {
                try {
                    MonitorRepository.runCheck(app, id);
                } finally {
                    if (remaining.decrementAndGet() == 0) {
                        AppExecutors.main(() -> {
                            if (!isAdded()) return;
                            progress.setVisibility(View.GONE);
                            renderSummary();
                            Toast.makeText(app, R.string.checked_all, Toast.LENGTH_SHORT).show();
                        });
                    }
                }
            });
        }
    }
}
