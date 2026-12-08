package com.serverwatch.app.util;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;

import androidx.annotation.ColorRes;
import androidx.annotation.StringRes;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.serverwatch.app.R;
import com.serverwatch.app.data.Monitor;

public final class UiUtils {

    private UiUtils() { }

    public static String text(EditText e) {
        return e.getText() == null ? "" : e.getText().toString().trim();
    }

    /** Untrimmed text, for passwords. */
    public static String raw(EditText e) {
        return e.getText() == null ? "" : e.getText().toString();
    }

    public static void tint(View v, int color) {
        v.setBackgroundTintList(ColorStateList.valueOf(color));
    }

    public static void hideKeyboard(View v) {
        InputMethodManager imm = (InputMethodManager) v.getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(v.getWindowToken(), 0);
    }

    /** Colour for a monitor's current state. */
    @ColorRes
    public static int statusColor(Monitor m) {
        if (!m.active) return R.color.neutral;
        if (m.status == Monitor.STATUS_UP) return R.color.success;
        if (m.status == Monitor.STATUS_DOWN) return R.color.error;
        return R.color.warning;
    }

    @StringRes
    public static int statusLabel(Monitor m) {
        if (!m.active) return R.string.status_paused;
        if (m.status == Monitor.STATUS_UP) return R.string.status_up;
        if (m.status == Monitor.STATUS_DOWN) return R.string.status_down;
        return R.string.status_pending;
    }

    /**
     * Android 15+ draws apps edge-to-edge. This pads the view so content never sits
     * under the status bar, navigation bar, display cutout or keyboard.
     */
    public static void applySystemBarPadding(View view, boolean top, boolean bottom) {
        final int l = view.getPaddingLeft(), t = view.getPaddingTop(),
                r = view.getPaddingRight(), b = view.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(view, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout()
                    | WindowInsetsCompat.Type.ime());
            v.setPadding(l + bars.left, t + (top ? bars.top : 0),
                    r + bars.right, b + (bottom ? bars.bottom : 0));
            return insets;
        });
        ViewCompat.requestApplyInsets(view);
    }

    public static String initials(String name) {
        if (name == null || name.trim().isEmpty()) return "?";
        String[] parts = name.trim().split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length && sb.length() < 2; i++) {
            if (!parts[i].isEmpty()) sb.append(Character.toUpperCase(parts[i].charAt(0)));
        }
        return sb.toString();
    }

    public static String firstName(String name) {
        if (name == null || name.trim().isEmpty()) return "";
        return name.trim().split("\\s+")[0];
    }
}
