package com.infomak.moailite;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.widget.FrameLayout;
import android.widget.VideoView;

/** Lightweight three-second, skippable H.264 splash with a hard timeout. */
public final class IntroActivity extends Activity {
    private static final long DURATION_MS = 3000;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable timeout = this::enterApp;
    private VideoView video;
    private boolean foreground, finished, started, interrupted;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        ScreenCalibration.fullscreen(this);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        video = new VideoView(this);
        video.setVideoURI(Uri.parse("android.resource://" + getPackageName() + "/" + R.raw.moai_intro));
        video.setOnPreparedListener(player -> { player.setLooping(false); if (foreground) video.start(); });
        video.setOnCompletionListener(player -> enterApp());
        video.setOnErrorListener((player, what, extra) -> { enterApp(); return true; });
        root.addView(video, new FrameLayout.LayoutParams(-1, -1));
        root.setContentDescription("MOAI GAMER. Presioná OK para entrar.");
        root.setOnClickListener(v -> enterApp());
        root.setOnTouchListener((v, event) -> { if (event.getAction()==MotionEvent.ACTION_UP) enterApp(); return true; });
        setContentView(root);
    }
    @Override protected void onStart() {
        super.onStart(); foreground = true;
        if (interrupted) { enterApp(); return; }
        if (!started) { started = true; handler.postDelayed(timeout, DURATION_MS + 300); video.start(); }
    }
    void enterApp() {
        if (finished || !foreground) return;
        finished = true; handler.removeCallbacks(timeout);
        if (video != null) video.stopPlayback();
        startActivity(new Intent(this, ActivationState.activated(this) ? MainActivity.class : ActivationActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
        finish(); overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    }
    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        int key=event.getKeyCode();
        if (key==KeyEvent.KEYCODE_DPAD_CENTER || key==KeyEvent.KEYCODE_ENTER || key==KeyEvent.KEYCODE_BUTTON_A) {
            if (event.getAction()==KeyEvent.ACTION_UP) enterApp(); return true;
        }
        return super.dispatchKeyEvent(event);
    }
    @Override public void onBackPressed() { finished=true;handler.removeCallbacks(timeout);finish(); }
    @Override protected void onStop() { foreground=false;interrupted=true;handler.removeCallbacks(timeout);super.onStop(); }
    @Override protected void onDestroy() { handler.removeCallbacks(timeout);super.onDestroy(); }
}
