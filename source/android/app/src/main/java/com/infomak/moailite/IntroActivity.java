package com.infomak.moailite;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;

/** Full-HD still splash. Shows the full image without cropping, then launches the app. */
public final class IntroActivity extends Activity {
    private static final long SPLASH_DURATION_MS = 4000;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable timeout = this::enterApp;
    private boolean foreground, finished, started, interrupted;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        ScreenCalibration.fullscreen(this);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        ImageView splash = new ImageView(this);
        splash.setImageResource(R.drawable.moai_deluxe_lite_splash);
        splash.setScaleType(ImageView.ScaleType.FIT_CENTER);
        splash.setAdjustViewBounds(false);
        root.addView(splash, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER));
        root.setContentDescription("MOAI Deluxe Lite. Presioná OK para entrar.");
        root.setOnClickListener(v -> enterApp());
        root.setOnTouchListener((v, event) -> {
            if (event.getAction() == MotionEvent.ACTION_UP) enterApp();
            return true;
        });
        setContentView(root);
    }

    @Override protected void onStart() {
        super.onStart();
        foreground = true;
        if (interrupted) { enterApp(); return; }
        if (!started) { started = true; handler.postDelayed(timeout, SPLASH_DURATION_MS); }
    }

    void enterApp() {
        if (finished || !foreground) return;
        finished = true;
        handler.removeCallbacks(timeout);
        startActivity(new Intent(this,
            ActivationState.activated(this) ? MainActivity.class : ActivationActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
        finish();
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    }

    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        int key = event.getKeyCode();
        if (key == KeyEvent.KEYCODE_DPAD_CENTER || key == KeyEvent.KEYCODE_ENTER ||
            key == KeyEvent.KEYCODE_NUMPAD_ENTER || key == KeyEvent.KEYCODE_SPACE ||
            key == KeyEvent.KEYCODE_BUTTON_A) {
            if (event.getAction() == KeyEvent.ACTION_UP) enterApp();
            return true;
        }
        return super.dispatchKeyEvent(event);
    }

    @Override public void onBackPressed() {
        finished = true;
        handler.removeCallbacks(timeout);
        finish();
    }
    @Override protected void onStop() {
        foreground = false;
        interrupted = true;
        handler.removeCallbacks(timeout);
        super.onStop();
    }
    @Override protected void onDestroy() {
        handler.removeCallbacks(timeout);
        super.onDestroy();
    }
}
