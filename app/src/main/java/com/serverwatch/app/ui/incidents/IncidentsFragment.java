package com.serverwatch.app.ui.incidents;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.ChipGroup;
import com.serverwatch.app.R;
import com.serverwatch.app.data.AppDatabase;
import com.serverwatch.app.ui.monitors.MonitorDetailActivity;
import com.serverwatch.app.util.Prefs;

/** History of every outage, ongoing ones first. */
public class IncidentsFragment extends Fragment {

    private IncidentAdapter adapter;
    private RecyclerView recycler;
    private View emptyView;
    private TextView tvEmptyText;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_incidents, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        recycler = view.findViewById(R.id.recycler);
        emptyView = view.findViewById(R.id.emptyView);
        tvEmptyText = view.findViewById(R.id.tvEmptyText);
        ChipGroup chips = view.findViewById(R.id.chipFilter);

        adapter = new IncidentAdapter(inc -> startActivity(new Intent(requireContext(), MonitorDetailActivity.class)
                .putExtra(MonitorDetailActivity.EXTRA_ID, inc.monitorId)));
        recycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        recycler.setAdapter(adapter);

        chips.setOnCheckedStateChangeListener((group, ids) -> {
            int id = ids.isEmpty() ? R.id.chipAll : ids.get(0);
            adapter.setMode(id == R.id.chipOngoing ? IncidentAdapter.SHOW_ONGOING
                    : id == R.id.chipResolved ? IncidentAdapter.SHOW_RESOLVED : IncidentAdapter.SHOW_ALL);
            updateEmpty(id);
        });

        AppDatabase.get(requireContext()).incidentDao().observeAll(Prefs.getUserId(requireContext()))
                .observe(getViewLifecycleOwner(), list -> {
                    adapter.submit(list);
                    updateEmpty(chips.getCheckedChipId());
                });
    }

    private void updateEmpty(int chipId) {
        boolean empty = adapter.isShownEmpty();
        emptyView.setVisibility(empty ? View.VISIBLE : View.GONE);
        recycler.setVisibility(empty ? View.GONE : View.VISIBLE);
        tvEmptyText.setText(chipId == R.id.chipOngoing ? R.string.empty_ongoing : R.string.empty_incidents);
    }
}
