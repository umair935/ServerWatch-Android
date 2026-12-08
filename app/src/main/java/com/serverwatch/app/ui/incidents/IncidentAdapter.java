package com.serverwatch.app.ui.incidents;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import com.serverwatch.app.R;
import com.serverwatch.app.data.Incident;
import com.serverwatch.app.util.Formatters;
import com.serverwatch.app.util.TimeUtils;
import com.serverwatch.app.util.UiUtils;

import java.util.ArrayList;
import java.util.List;

public class IncidentAdapter extends RecyclerView.Adapter<IncidentAdapter.VH> {

    public static final int SHOW_ALL = 0, SHOW_ONGOING = 1, SHOW_RESOLVED = 2;

    public interface OnClick { void onClick(Incident i); }

    private final List<Incident> all = new ArrayList<>();
    private final List<Incident> shown = new ArrayList<>();
    private final OnClick onClick;
    private int mode = SHOW_ALL;

    public IncidentAdapter(OnClick onClick) {
        this.onClick = onClick;
    }

    public void submit(List<Incident> list) {
        all.clear();
        if (list != null) all.addAll(list);
        apply();
    }

    public void setMode(int mode) {
        this.mode = mode;
        apply();
    }

    public boolean isShownEmpty() { return shown.isEmpty(); }

    private void apply() {
        final List<Incident> next = new ArrayList<>();
        for (Incident i : all) {
            if (mode == SHOW_ONGOING && !i.isOngoing()) continue;
            if (mode == SHOW_RESOLVED && i.isOngoing()) continue;
            next.add(i);
        }
        final List<Incident> old = new ArrayList<>(shown);
        DiffUtil.DiffResult diff = DiffUtil.calculateDiff(new DiffUtil.Callback() {
            @Override public int getOldListSize() { return old.size(); }
            @Override public int getNewListSize() { return next.size(); }
            @Override public boolean areItemsTheSame(int o, int n) { return old.get(o).id == next.get(n).id; }
            @Override public boolean areContentsTheSame(int o, int n) {
                return old.get(o).resolvedAt == next.get(n).resolvedAt;
            }
        });
        shown.clear();
        shown.addAll(next);
        diff.dispatchUpdatesTo(this);
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_incident, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Incident inc = shown.get(position);
        Context c = h.itemView.getContext();
        long now = System.currentTimeMillis();
        boolean ongoing = inc.isOngoing();

        UiUtils.tint(h.iconBg, ContextCompat.getColor(c, ongoing ? R.color.error : R.color.success));
        h.icon.setImageResource(ongoing ? R.drawable.ic_warning : R.drawable.ic_check);
        h.name.setText(inc.monitorName);
        h.reason.setText(inc.reason);
        h.started.setText(c.getString(R.string.incident_started, TimeUtils.formatDateTime(c, inc.startedAt)));
        h.duration.setText(ongoing
                ? c.getString(R.string.incident_ongoing, Formatters.duration(inc.durationMs(now)))
                : c.getString(R.string.incident_resolved, Formatters.duration(inc.durationMs(now))));
        h.duration.setTextColor(ContextCompat.getColor(c, ongoing ? R.color.error : R.color.text_secondary));
        h.itemView.setOnClickListener(v -> onClick.onClick(inc));
    }

    @Override
    public int getItemCount() { return shown.size(); }

    static class VH extends RecyclerView.ViewHolder {
        final View iconBg;
        final ImageView icon;
        final TextView name, reason, started, duration;

        VH(View v) {
            super(v);
            iconBg = v.findViewById(R.id.iconBg);
            icon = v.findViewById(R.id.ivIcon);
            name = v.findViewById(R.id.tvName);
            reason = v.findViewById(R.id.tvReason);
            started = v.findViewById(R.id.tvStarted);
            duration = v.findViewById(R.id.tvDuration);
        }
    }
}
