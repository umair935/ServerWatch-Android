package com.serverwatch.app.ui.monitors;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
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
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.android.material.textfield.TextInputEditText;
import com.serverwatch.app.R;
import com.serverwatch.app.data.AppDatabase;
import com.serverwatch.app.util.Prefs;

import java.util.List;

/** All monitors with search and status filters. */
public class MonitorsFragment extends Fragment {

    private MonitorAdapter adapter;
    private RecyclerView recycler;
    private View emptyView, controls;
    private TextView tvEmptyTitle, tvEmptyText;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_monitors, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        recycler = view.findViewById(R.id.recycler);
        emptyView = view.findViewById(R.id.emptyView);
        controls = view.findViewById(R.id.controls);
        tvEmptyTitle = view.findViewById(R.id.tvEmptyTitle);
        tvEmptyText = view.findViewById(R.id.tvEmptyText);
        TextInputEditText etSearch = view.findViewById(R.id.etSearch);
        ChipGroup chips = view.findViewById(R.id.chipFilter);
        ExtendedFloatingActionButton fab = view.findViewById(R.id.fabAdd);

        adapter = new MonitorAdapter(m -> {
            Intent i = new Intent(requireContext(), MonitorDetailActivity.class);
            i.putExtra(MonitorDetailActivity.EXTRA_ID, m.id);
            startActivity(i);
        });
        recycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        recycler.setAdapter(adapter);
        recycler.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView rv, int dx, int dy) {
                if (dy > 8) fab.shrink();
                else if (dy < -8) fab.extend();
            }
        });

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {
                adapter.setQuery(s.toString());
                updateEmpty();
            }
            @Override public void afterTextChanged(Editable s) { }
        });

        chips.setOnCheckedStateChangeListener((group, checkedIds) -> {
            int id = checkedIds.isEmpty() ? R.id.chipAll : checkedIds.get(0);
            int f = MonitorAdapter.FILTER_ALL;
            if (id == R.id.chipUp) f = MonitorAdapter.FILTER_UP;
            else if (id == R.id.chipDown) f = MonitorAdapter.FILTER_DOWN;
            else if (id == R.id.chipPaused) f = MonitorAdapter.FILTER_PAUSED;
            adapter.setFilter(f);
            updateEmpty();
        });

        fab.setOnClickListener(v -> startActivity(new Intent(requireContext(), AddEditMonitorActivity.class)));

        AppDatabase.get(requireContext()).monitorDao().observeAll(Prefs.getUserId(requireContext()))
                .observe(getViewLifecycleOwner(), (List<com.serverwatch.app.data.Monitor> list) -> {
                    adapter.submit(list);
                    updateEmpty();
                });
    }

    private void updateEmpty() {
        boolean none = !adapter.hasAny();
        boolean empty = adapter.isShownEmpty();
        controls.setVisibility(none ? View.GONE : View.VISIBLE);
        emptyView.setVisibility(empty ? View.VISIBLE : View.GONE);
        recycler.setVisibility(empty ? View.GONE : View.VISIBLE);
        tvEmptyTitle.setText(none ? R.string.empty_monitors_title : R.string.empty_filter_title);
        tvEmptyText.setText(none ? R.string.empty_monitors_text : R.string.empty_filter_text);
    }
}
