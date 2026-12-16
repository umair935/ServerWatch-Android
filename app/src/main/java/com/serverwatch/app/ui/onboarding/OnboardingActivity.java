package com.serverwatch.app.ui.onboarding;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager2.widget.ViewPager2;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.tabs.TabLayout;
import com.google.android.material.tabs.TabLayoutMediator;
import com.serverwatch.app.R;
import com.serverwatch.app.ui.auth.LoginActivity;
import com.serverwatch.app.util.Prefs;
import com.serverwatch.app.util.UiUtils;

/** Three-page introduction shown on the first launch. */
public class OnboardingActivity extends AppCompatActivity {

    private static final int[] ICONS = {R.drawable.ic_dns, R.drawable.ic_notifications, R.drawable.ic_lock_check};
    private static final int[] TITLES = {R.string.onb_title_1, R.string.onb_title_2, R.string.onb_title_3};
    private static final int[] TEXTS = {R.string.onb_text_1, R.string.onb_text_2, R.string.onb_text_3};

    private ViewPager2 pager;
    private MaterialButton btnNext;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_onboarding);
        UiUtils.applySystemBarPadding(findViewById(R.id.root), true, true);

        pager = findViewById(R.id.pager);
        btnNext = findViewById(R.id.btnNext);
        pager.setAdapter(new PageAdapter());
        pager.setPageTransformer((page, position) -> {
            float abs = Math.abs(position);
            page.setAlpha(1f - abs * 0.6f);
            View art = page.findViewById(R.id.art);
            if (art != null) {
                float scale = 1f - abs * 0.25f;
                art.setScaleX(scale);
                art.setScaleY(scale);
                art.setTranslationX(position * page.getWidth() * 0.35f);
            }
        });
        new TabLayoutMediator(findViewById(R.id.dots), pager, (tab, pos) ->
                tab.setContentDescription(getString(R.string.onb_page, pos + 1, TITLES.length))).attach();

        pager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                boolean last = position == TITLES.length - 1;
                btnNext.setText(last ? R.string.get_started : R.string.next);
            }
        });
        btnNext.setOnClickListener(v -> {
            int p = pager.getCurrentItem();
            if (p < TITLES.length - 1) pager.setCurrentItem(p + 1, true);
            else finishOnboarding();
        });
        findViewById(R.id.btnSkip).setOnClickListener(v -> finishOnboarding());
    }

    private void finishOnboarding() {
        Prefs.setOnboardingDone(this);
        startActivity(new Intent(this, LoginActivity.class));
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        finish();
    }

    private static class PageAdapter extends RecyclerView.Adapter<PageAdapter.VH> {
        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_onboarding, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            h.icon.setImageResource(ICONS[position]);
            h.title.setText(TITLES[position]);
            h.text.setText(TEXTS[position]);
        }

        @Override
        public int getItemCount() { return TITLES.length; }

        static class VH extends RecyclerView.ViewHolder {
            final ImageView icon;
            final TextView title, text;

            VH(View v) {
                super(v);
                icon = v.findViewById(R.id.ivIcon);
                title = v.findViewById(R.id.tvTitle);
                text = v.findViewById(R.id.tvText);
            }
        }
    }
}
