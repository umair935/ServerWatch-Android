package com.serverwatch.app.ui.lock;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;

import com.serverwatch.app.R;

/**
 * Base for screens that show the user's data. When App lock is on, a cover hides the
 * screen until the user unlocks with fingerprint, face or the phone's screen lock.
 */
public abstract class SecureActivity extends AppCompatActivity {

    private View cover;
    private boolean prompting;

    @Override
    protected void onResume() {
        super.onResume();
        if (AppLock.needsUnlock(this)) {
            showCover();
            if (!prompting) prompt();
        } else {
            hideCover();
        }
    }

    private void showCover() {
        if (cover != null) return;
        ViewGroup root = findViewById(android.R.id.content);
        cover = LayoutInflater.from(this).inflate(R.layout.view_lock_cover, root, false);
        cover.findViewById(R.id.btnUnlock).setOnClickListener(v -> prompt());
        root.addView(cover);
    }

    private void hideCover() {
        if (cover == null) return;
        View c = cover;
        cover = null;
        c.animate().alpha(0f).setDuration(220).withEndAction(() -> {
            if (c.getParent() instanceof ViewGroup) ((ViewGroup) c.getParent()).removeView(c);
        }).start();
    }

    private void prompt() {
        if (!AppLock.isAvailable(this)) { // lock removed from the phone: don't trap the user
            AppLock.markUnlocked();
            hideCover();
            return;
        }
        prompting = true;
        BiometricPrompt bp = new BiometricPrompt(this, ContextCompat.getMainExecutor(this),
                new BiometricPrompt.AuthenticationCallback() {
                    @Override
                    public void onAuthenticationSucceeded(@NonNull BiometricPrompt.AuthenticationResult r) {
                        prompting = false;
                        AppLock.markUnlocked();
                        hideCover();
                    }

                    @Override
                    public void onAuthenticationError(int code, @NonNull CharSequence msg) {
                        prompting = false; // cover stays; the Unlock button tries again
                    }
                });
        bp.authenticate(new BiometricPrompt.PromptInfo.Builder()
                .setTitle(getString(R.string.unlock_title))
                .setSubtitle(getString(R.string.unlock_subtitle))
                .setAllowedAuthenticators(AppLock.AUTHENTICATORS)
                .build());
    }
}
