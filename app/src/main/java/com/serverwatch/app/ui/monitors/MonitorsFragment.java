package com.serverwatch.app.ui.monitors;

import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.serverwatch.app.R;
import com.serverwatch.app.data.AppDatabase;
import com.serverwatch.app.data.Monitor;
import com.serverwatch.app.monitor.NetworkUtils;
import com.serverwatch.app.util.AppExecutors;
import com.serverwatch.app.util.Prefs;

import java.util.List;

/** All monitors with search, status and group filters, pull-to-refresh and swipe-to-pause. */
public class MonitorsFragment extends Fragment {

    private MonitorAdapter adapter;
    private RecyclerView recycler;
    private SwipeRefreshLayout refresh;
    private View emptyView, controls;
    private ChipGroup groupChips;
    private View groupScroll;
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
        refresh = view.findViewById(R.id.refresh);
        emptyView = view.findViewById(R.id.emptyView);
        controls = view.findViewById(R.id.controls);
        groupChips = view.findViewById(R.id.chipGroups);
        groupScroll = view.findViewById(R.id.groupScroll);
        tvEmptyTitle = view.findViewById(R.id.tvEmptyTitle);
        tvEmptyText = view.findViewById(R.id.tvEmptyText);
        TextInputEditText etSearch = view.findViewById(R.id.etSearch);
        ChipGroup chips = view.findViewById(R.id.chipFilter);
        ExtendedFloatingActionButton fab = view.findViewById(R.id.fabAdd);

        adapter = new MonitorAdapter((m, card) -> MonitorDetailActivity.open(requireActivity(), m.id, card));
        recycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        recycler.setAdapter(adapter);
        recycler.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView rv, int dx, int dy) {
                if (dy > 8) fab.shrink();
                else if (dy < -8) fab.extend();
            }
        });
        new ItemTouchHelper(new SwipeToPause()).attachToRecyclerView(recycler);

        refresh.setColorSchemeColors(ContextCompat.getColor(requireContext(), R.color.brand));
        refresh.setOnRefreshListener(this::checkAll);
        // The list sits inside a FrameLayout, so tell the refresh layout when the list can still scroll up.
        refresh.setOnChildScrollUpCallback((parent, child) -> recycler.canScrollVertically(-1));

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

        long userId = Prefs.getUserId(requireContext());
        AppDatabase db = AppDatabase.get(requireContext());
        db.monitorDao().observeAll(userId).observe(getViewLifecycleOwner(), (List<Monitor> list) -> {
            adapter.submit(list);
            updateEmpty();
        });
        db.monitorDao().observeGroups(userId).observe(getViewLifecycleOwner(), this::renderGroups);
    }

    private void renderGroups(List<String> groups) {
        boolean any = groups != null && !groups.isEmpty();
        groupScroll.setVisibility(any ? View.VISIBLE : View.GONE);
        groupChips.setOnCheckedStateChangeListener(null);
        groupChips.removeAllViews();
        if (!any) {
            adapter.setGroup(null);
            return;
        }
        Chip all = makeChip(getString(R.string.all_groups));
        groupChips.addView(all);
        all.setChecked(true);
        for (String g : groups) groupChips.addView(makeChip(g));
        adapter.setGroup(null);
        groupChips.setOnCheckedStateChangeListener((group, ids) -> {
            Chip chip = ids.isEmpty() ? null : group.findViewById(ids.get(0));
            String name = chip == null || chip == all ? null : chip.getText().toString();
            adapter.setGroup(name);
            updateEmpty();
        });
    }

    private Chip makeChip(String text) {
        Chip chip = (Chip) LayoutInflater.from(requireContext()).inflate(R.layout.chip_group_filter, groupChips, false);
        chip.setId(View.generateViewId());
        chip.setText(text);
        return chip;
    }

    private void checkAll() {
        if (!NetworkUtils.isOnline(requireContext())) {
            refresh.setRefreshing(false);
            Toast.makeText(requireContext(), R.string.offline, Toast.LENGTH_SHORT).show();
            return;
        }
        CheckRunner.checkAll(requireContext(), () -> {
            if (isAdded()) refresh.setRefreshing(false);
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

    /** Swipe a card left or right to pause / resume it, with Undo. */
    private class SwipeToPause extends ItemTouchHelper.SimpleCallback {
        private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();

        SwipeToPause() {
            super(0, ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT);
        }

        @Override
        public boolean onMove(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder vh,
                              @NonNull RecyclerView.ViewHolder target) {
            return false;
        }

        @Override
        public void onSwiped(@NonNull RecyclerView.ViewHolder vh, int direction) {
            int pos = vh.getBindingAdapterPosition();
            if (pos == RecyclerView.NO_POSITION) return;
            Monitor m = adapter.itemAt(pos);
            setActive(m, !m.active);
            Snackbar.make(recycler, getString(m.active ? R.string.paused_named : R.string.resumed_named, m.name),
                            Snackbar.LENGTH_LONG)
                    .setAnchorView(R.id.fabAdd)
                    .setAction(R.string.undo, v -> setActive(m, m.active))
                    .show();
        }

        private void setActive(Monitor m, boolean active) {
            final android.content.Context app = requireContext().getApplicationContext();
            AppExecutors.io(() -> {
                AppDatabase db = AppDatabase.get(app);
                Monitor fresh = db.monitorDao().getById(m.id);
                if (fresh == null) return;
                fresh.active = active;
                db.monitorDao().update(fresh);
            });
        }

        @Override
        public void onChildDraw(@NonNull Canvas c, @NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder vh,
                                float dX, float dY, int state, boolean active) {
            View item = vh.itemView;
            if (dX != 0) {
                int pos = vh.getBindingAdapterPosition();
                boolean paused = pos != RecyclerView.NO_POSITION && !adapter.itemAt(pos).active;
                bg.setColor(ContextCompat.getColor(rv.getContext(), paused ? R.color.success : R.color.neutral));
                float r = 20 * rv.getResources().getDisplayMetrics().density;
                if (dX > 0) rect.set(item.getLeft(), item.getTop(), item.getLeft() + dX, item.getBottom());
                else rect.set(item.getRight() + dX, item.getTop(), item.getRight(), item.getBottom());
                c.drawRoundRect(rect, r, r, bg);
                Drawable icon = ContextCompat.getDrawable(rv.getContext(), paused ? R.drawable.ic_play : R.drawable.ic_pause);
                if (icon != null) {
                    icon.setTint(0xFFFFFFFF);
                    int size = icon.getIntrinsicWidth();
                    int top = item.getTop() + (item.getHeight() - size) / 2;
                    int margin = (int) (24 * rv.getResources().getDisplayMetrics().density);
                    int left = dX > 0 ? item.getLeft() + margin : item.getRight() - margin - size;
                    if (Math.abs(dX) > margin + size) {
                        icon.setBounds(left, top, left + size, top + size);
                        icon.draw(c);
                    }
                }
            }
            super.onChildDraw(c, rv, vh, dX, dY, state, active);
        }
    }
}
