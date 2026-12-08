package com.serverwatch.app.ui.profile;

import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.text.HtmlCompat;

import com.serverwatch.app.R;
import com.serverwatch.app.util.UiUtils;
import com.google.android.material.appbar.MaterialToolbar;

public class PrivacyPolicyActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_privacy);
        UiUtils.applySystemBarPadding(findViewById(R.id.root), true, true);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        TextView body = findViewById(R.id.tvBody);
        body.setText(HtmlCompat.fromHtml(getString(R.string.privacy_policy_html),
                HtmlCompat.FROM_HTML_MODE_COMPACT));
    }
}
