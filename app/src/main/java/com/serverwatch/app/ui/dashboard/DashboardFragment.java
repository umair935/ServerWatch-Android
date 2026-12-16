package com.serverwatch.app.ui.dashboard;

import android.animation.ValueAnimator;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.widget.NestedScrollView;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.serverwatch.app.R;
import com.serverwatch.app.data.AppDatabase;
import com.serverwatch.app.data.Monitor;
import com.serverwatch.app.data.UptimeStats;
import com.serverwatch.app.monitor.NetworkUtils;
import com.serverwatch.app.monitor.NotificationHelper;
import com.serverwatch.app.ui.monitors.AddEditMonitorActivity;
import com.serverwatch.app.ui.monitors.CheckRunner;
import com.serverwatch.app.ui.monitors.MonitorAdapter;
import com.serverwatch.app.ui.monitors.MonitorDetailActivity;
import com.serverwatch.app.util.Formatters;
import com.serverwatch.app.util.Prefs;
import com.serverwatch.app.util.ReportBuilder;
import com.serverwatch.app.util.TimeUtils;

import java.util.ArrayList;
import java.util.List;

/** Overall health: status header, animated counters, 24-hour stats and the monitor list. */
public class DashboardFragment extends Fragment {

    private final List<Monitor> monitors = new ArrayList<>();

    private SwipeRefreshLayout refresh;
    private View header, emptyView, notifCard, listCard;
    private TextView tvHeadline, tvSubline, tvUp, tvDown, tvPaused, tvUptime, tvAvg, tvChecks;
    private MaterialButton btnCheckAll;
    private MonitorAdapter adapter;
    private int lastHeader;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_dashboard, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        refresh = view.findViewById(R.id.refresh);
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

        adapter = new MonitorAdapter((m, card) -> MonitorDetailActivity.open(requireActivity(), m.id, card));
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

        refresh.setColorSchemeColors(ContextCompat.getColor(requireContext(), R.color.brand));
        refresh.setOnRefreshListener(this::checkAll);
        btnCheckAll.setOnClickListener(v -> {
            refresh.setRefreshing(true);
            checkAll();
        });
        view.findViewById(R.id.btnShare).setOnClickListener(v -> ReportBuilder.shareOverview(requireActivity()));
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
        renderSummary();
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
        countTo(tvUp, up);
        countTo(tvDown, down);
        countTo(tvPaused, paused);

        boolean empty = monitors.isEmpty();
        emptyView.setVisibility(empty ? View.VISIBLE : View.GONE);
        listCard.setVisibility(empty ? View.GONE : View.VISIBLE);

        int bg;
        if (empty) {
            bg = R.drawable.bg_header;
            tvHeadline.setText(R.string.headline_empty);
            tvSubline.setText(R.string.subline_empty);
        } else if (down > 0) {
            bg = R.drawable.bg_header_down;
            tvHeadline.setText(getResources().getQuantityString(R.plurals.headline_down, down, down));
            tvSubline.setText(lastCheckText(lastCheck));
        } else if (up == 0) {
            bg = R.drawable.bg_header;
            tvHeadline.setText(R.string.headline_waiting);
            tvSubline.setText(lastCheckText(lastCheck));
        } else {
            bg = R.drawable.bg_header_up;
            tvHeadline.setText(R.string.headline_all_up);
            tvSubline.setText(lastCheckText(lastCheck));
        }
        if (bg != lastHeader) {
            header.setBackgroundResource(bg);
            if (lastHeader != 0) { // gentle "pop" when the overall state changes
                header.setScaleX(0.96f);
                header.setScaleY(0.96f);
                header.animate().scaleX(1f).scaleY(1f).setDuration(350)
                        .setInterpolator(new DecelerateInterpolator()).start();
            }
            lastHeader = bg;
        }
        btnCheckAll.setEnabled(monitors.size() - paused > 0 && !refresh.isRefreshing());
    }

    /** Animates a counter from its current value to the new one. */
    private static void countTo(TextView tv, int target) {
        int from;
        try {
            from = Integer.parseInt(tv.getText().toString());
        } catch (NumberFormatException e) {
            from = 0;
        }
        if (from == target) {
            tv.setText(String.valueOf(target));
            return;
        }
        ValueAnimator a = ValueAnimator.ofInt(from, target);
        a.setDuration(600);
        a.setInterpolator(new DecelerateInterpolator());
        a.addUpdateListener(an -> tv.setText(String.valueOf(an.getAnimatedValue())));
        a.start();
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
            refresh.setRefreshing(false);
            Toast.makeText(requireContext(), R.string.offline, Toast.LENGTH_SHORT).show();
            return;
        }
        btnCheckAll.setEnabled(false);
        CheckRunner.checkAll(requireContext(), () -> {
            if (!isAdded()) return;
            refresh.setRefreshing(false);
            renderSummary();
        });
    }
}
