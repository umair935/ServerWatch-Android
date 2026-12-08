package com.serverwatch.app.ui.monitors;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import com.serverwatch.app.R;
import com.serverwatch.app.data.Monitor;
import com.serverwatch.app.util.Formatters;
import com.serverwatch.app.util.UiUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MonitorAdapter extends RecyclerView.Adapter<MonitorAdapter.VH> {

    public static final int FILTER_ALL = 0, FILTER_UP = 1, FILTER_DOWN = 2, FILTER_PAUSED = 3;

    public interface OnClick { void onClick(Monitor m); }

    private final List<Monitor> all = new ArrayList<>();
    private final List<Monitor> shown = new ArrayList<>();
    private final OnClick onClick;
    private String query = "";
    private int filter = FILTER_ALL;

    public MonitorAdapter(OnClick onClick) {
        this.onClick = onClick;
    }

    public void submit(List<Monitor> list) {
        all.clear();
        if (list != null) all.addAll(list);
        apply();
    }

    public void setQuery(String q) {
        query = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        apply();
    }

    public void setFilter(int f) {
        filter = f;
        apply();
    }

    public boolean hasAny() { return !all.isEmpty(); }

    public boolean isShownEmpty() { return shown.isEmpty(); }

    private void apply() {
        final List<Monitor> next = new ArrayList<>();
        for (Monitor m : all) {
            boolean match = query.isEmpty()
                    || m.name.toLowerCase(Locale.ROOT).contains(query)
                    || m.target().toLowerCase(Locale.ROOT).contains(query);
            boolean pass;
            switch (filter) {
                case FILTER_UP: pass = m.active && m.status == Monitor.STATUS_UP; break;
                case FILTER_DOWN: pass = m.active && m.status == Monitor.STATUS_DOWN; break;
                case FILTER_PAUSED: pass = !m.active; break;
                default: pass = true;
            }
            if (match && pass) next.add(m);
        }
        final List<Monitor> old = new ArrayList<>(shown);
        DiffUtil.DiffResult diff = DiffUtil.calculateDiff(new DiffUtil.Callback() {
            @Override public int getOldListSize() { return old.size(); }
            @Override public int getNewListSize() { return next.size(); }
            @Override public boolean areItemsTheSame(int o, int n) { return old.get(o).id == next.get(n).id; }
            @Override public boolean areContentsTheSame(int o, int n) { return sameContent(old.get(o), next.get(n)); }
        });
        shown.clear();
        shown.addAll(next);
        diff.dispatchUpdatesTo(this);
    }

    private static boolean sameContent(Monitor a, Monitor b) {
        return a.name.equals(b.name) && a.target().equals(b.target()) && a.active == b.active
                && a.status == b.status && a.lastCheckedAt == b.lastCheckedAt
                && a.lastResponseMs == b.lastResponseMs;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_monitor, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Monitor m = shown.get(position);
        Context c = h.itemView.getContext();
        int color = ContextCompat.getColor(c, UiUtils.statusColor(m));

        UiUtils.tint(h.dot, color);
        h.name.setText(m.name);
        h.target.setText(m.target());
        h.status.setText(UiUtils.statusLabel(m));
        UiUtils.tint(h.status, color);

        long now = System.currentTimeMillis();
        String meta = m.lastCheckedAt > 0
                ? c.getString(R.string.monitor_meta, Formatters.responseTime(m.lastResponseMs),
                Formatters.ago(m.lastCheckedAt, now))
                : c.getString(R.string.not_checked_yet);
        h.meta.setText(meta);
        h.itemView.setContentDescription(m.name + ", " + c.getString(UiUtils.statusLabel(m)) + ", " + meta);
        h.itemView.setOnClickListener(v -> onClick.onClick(m));
    }

    @Override
    public int getItemCount() { return shown.size(); }

    static class VH extends RecyclerView.ViewHolder {
        final View dot;
        final TextView name, target, status, meta;

        VH(View v) {
            super(v);
            dot = v.findViewById(R.id.statusDot);
            name = v.findViewById(R.id.tvName);
            target = v.findViewById(R.id.tvTarget);
            status = v.findViewById(R.id.tvStatus);
            meta = v.findViewById(R.id.tvMeta);
        }
    }
}
