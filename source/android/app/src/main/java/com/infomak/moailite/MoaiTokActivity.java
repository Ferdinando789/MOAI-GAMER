package com.infomak.moailite;

import android.app.Activity;
import android.app.AlertDialog;
import android.net.Uri;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.WindowManager;
import android.webkit.WebResourceRequest;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.view.Gravity;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.View;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** TikTok's web player with OpenTikTok-inspired remote control navigation. */
public final class MoaiTokActivity extends Activity {
    private static final String FEED = "https://www.tiktok.com/foryou";
    private static final String PAUSE = "document.querySelectorAll('video').forEach(v => v.pause());";
    private WebView web;
    private String remoteScript;
    private Button search;
    private Button pointerButton;
    private PointerOverlay pointer;
    private float pointerX = 0.5f;
    private float pointerY = 0.5f;
    private String query = "";

    @Override protected void onCreate(Bundle state) {
        Appearance.theme(this);
        super.onCreate(state);
        ScreenCalibration.fullscreen(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        try (InputStream input = getAssets().open("moaitok/remote.js")) {
            remoteScript = new String(AppUpdates.readLimited(input, 16384), StandardCharsets.UTF_8);
            web = new WebView(this);
        } catch (Exception error) {
            Toast.makeText(this, "MoaiTok necesita Android System WebView actualizado.", Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        web.setBackgroundColor(android.graphics.Color.BLACK);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.getSettings().setAllowFileAccess(false);
        web.getSettings().setAllowContentAccess(false);
        web.getSettings().setMediaPlaybackRequiresUserGesture(false);
        String ua = web.getSettings().getUserAgentString();
        web.getSettings().setUserAgentString(ua.replaceFirst("\\([^)]*\\)", "(X11; Linux x86_64)")
            .replace(" Mobile", ""));
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return request.isForMainFrame() && !isTikTok(request.getUrl());
            }
            @Override public void onReceivedError(WebView view, WebResourceRequest request,
                android.webkit.WebResourceError error) {
                if (request.isForMainFrame() && !isFinishing()) {
                    new AlertDialog.Builder(MoaiTokActivity.this)
                        .setTitle("MoaiTok")
                        .setMessage("No se pudo abrir TikTok. Revisá la conexión y volvé a intentar.")
                        .setPositiveButton("Reintentar", (dialog, which) -> view.loadUrl(FEED))
                        .setNegativeButton("Volver", (dialog, which) -> finish())
                        .show();
                }
            }
        });
        buildScreen();
        if (state != null) query = state.getString("query", "");
        web.requestFocus();
        if (state == null || web.restoreState(state) == null) web.loadUrl(FEED);
    }

    private void buildScreen() {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(0xff09192b);
        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setPadding(dp(16), dp(4), dp(16), dp(4));

        TextView title = new TextView(this);
        title.setText("MoaiTok");
        title.setTextColor(0xfff4f8fe);
        title.setTextSize(21);
        toolbar.addView(title, new LinearLayout.LayoutParams(0, -2, 1));

        Button feed = new Button(this);
        feed.setText("Para ti");
        Appearance.arcadeControl(feed);
        feed.setOnClickListener(v -> {
            web.loadUrl(FEED);
            web.requestFocus();
        });
        toolbar.addView(feed, new LinearLayout.LayoutParams(-2, dp(46)));

        search = new Button(this);
        search.setText("Buscar");
        search.setCompoundDrawablesRelativeWithIntrinsicBounds(android.R.drawable.ic_menu_search, 0, 0, 0);
        Appearance.arcadeControl(search);
        search.setOnClickListener(v -> openSearch());
        LinearLayout.LayoutParams searchLayout = new LinearLayout.LayoutParams(-2, dp(46));
        searchLayout.setMarginStart(dp(8));
        toolbar.addView(search, searchLayout);

        pointerButton = new Button(this);
        pointerButton.setText("Puntero");
        Appearance.arcadeControl(pointerButton);
        pointerButton.setOnClickListener(v -> setPointerMode(true));
        LinearLayout.LayoutParams pointerLayout = new LinearLayout.LayoutParams(-2, dp(46));
        pointerLayout.setMarginStart(dp(8));
        toolbar.addView(pointerButton, pointerLayout);

        web.setFocusable(true);
        web.setFocusableInTouchMode(true);
        web.setId(View.generateViewId());
        feed.setNextFocusDownId(web.getId());
        search.setNextFocusDownId(web.getId());
        page.addView(toolbar, new LinearLayout.LayoutParams(-1, -2));
        pointerButton.setNextFocusDownId(web.getId());
        FrameLayout content = new FrameLayout(this);
        content.addView(web, new FrameLayout.LayoutParams(-1, -1));
        pointer = new PointerOverlay();
        pointer.setVisibility(View.GONE);
        content.addView(pointer, new FrameLayout.LayoutParams(-1, -1));
        page.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(page);
        ScreenCalibration.apply(this, page);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void openSearch() {
        if (pointer.getVisibility() == View.VISIBLE) setPointerMode(false);
        MoaiKeyboard.search(this, "Buscar videos en MoaiTok", query, null, value -> {
            String term = value.trim();
            if (term.isEmpty()) return;
            query = term;
            Uri url = Uri.parse("https://www.tiktok.com/search").buildUpon()
                .appendQueryParameter("q", term).build();
            web.loadUrl(url.toString());
            web.requestFocus();
        });
    }

    private static boolean isTikTok(Uri url) {
        String host = url.getHost();
        return "https".equals(url.getScheme()) && host != null &&
            (host.equals("tiktok.com") || host.endsWith(".tiktok.com"));
    }

    private void setPointerMode(boolean enabled) {
        pointer.setVisibility(enabled ? View.VISIBLE : View.GONE);
        if (enabled) {
            web.requestFocus();
            Toast.makeText(this, "Flechas: mover · OK: tocar · Atrás: salir del puntero", Toast.LENGTH_SHORT).show();
        } else {
            pointerButton.requestFocus();
        }
    }

    private boolean handlePointer(KeyEvent event) {
        int key = event.getKeyCode();
        boolean released = event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled();
        switch (key) {
            case KeyEvent.KEYCODE_BACK:
                if (released) setPointerMode(false);
                return true;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
            case KeyEvent.KEYCODE_BUTTON_A:
                if (released) tapPointer();
                return true;
            case KeyEvent.KEYCODE_DPAD_UP:
            case KeyEvent.KEYCODE_DPAD_DOWN:
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                if (event.getAction() == KeyEvent.ACTION_DOWN) movePointer(key, event.getRepeatCount());
                return true;
            default:
                return false;
        }
    }

    private void movePointer(int key, int repeat) {
        int width = web.getWidth();
        int height = web.getHeight();
        if (width == 0 || height == 0) return;
        float step = dp(13 + Math.min(repeat, 10) * 3);
        if (key == KeyEvent.KEYCODE_DPAD_LEFT) pointerX -= step / width;
        if (key == KeyEvent.KEYCODE_DPAD_RIGHT) pointerX += step / width;
        if (key == KeyEvent.KEYCODE_DPAD_UP) pointerY -= step / height;
        if (key == KeyEvent.KEYCODE_DPAD_DOWN) pointerY += step / height;
        pointerX = Math.max(0.01f, Math.min(0.99f, pointerX));
        pointerY = Math.max(0.01f, Math.min(0.99f, pointerY));
        pointer.invalidate();
    }

    private void tapPointer() {
        if (web.getWidth() == 0 || web.getHeight() == 0) return;
        long now = SystemClock.uptimeMillis();
        float x = pointerX * web.getWidth();
        float y = pointerY * web.getHeight();
        MotionEvent down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, x, y, 0);
        MotionEvent up = MotionEvent.obtain(now, now, MotionEvent.ACTION_UP, x, y, 0);
        down.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        up.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        try {
            web.dispatchTouchEvent(down);
            web.dispatchTouchEvent(up);
        } finally {
            down.recycle();
            up.recycle();
        }
    }

    private final class PointerOverlay extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        PointerOverlay() {
            super(MoaiTokActivity.this);
            setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override protected void onDraw(Canvas canvas) {
            float x = pointerX * getWidth();
            float y = pointerY * getHeight();
            paint.setColor(0xff071525);
            canvas.drawCircle(x, y, dp(10), paint);
            paint.setColor(0xff66e5f3);
            canvas.drawCircle(x, y, dp(7), paint);
            paint.setColor(0xff071525);
            canvas.drawCircle(x, y, dp(2), paint);
        }
    }

    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        if (web == null) return super.dispatchKeyEvent(event);
        if (pointer.getVisibility() == View.VISIBLE && handlePointer(event)) return true;
        int key = event.getKeyCode();
        if (key == KeyEvent.KEYCODE_BACK) {
            if (event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled()) {
                if (web.hasFocus() && web.canGoBack()) web.goBack();
                else if (web.hasFocus()) search.requestFocus();
                else finish();
            }
            return true;
        }
        if (key == KeyEvent.KEYCODE_SEARCH || key == KeyEvent.KEYCODE_MENU) {
            if (event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled()) openSearch();
            return true;
        }
        if (!web.hasFocus()) {
            if (key != KeyEvent.KEYCODE_DPAD_DOWN) return super.dispatchKeyEvent(event);
            if (event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled()) web.requestFocus();
            return true;
        }
        int direction;
        switch (key) {
            case KeyEvent.KEYCODE_DPAD_LEFT: direction = -2; break;
            case KeyEvent.KEYCODE_DPAD_RIGHT: direction = 2; break;
            case KeyEvent.KEYCODE_DPAD_UP: direction = -1; break;
            case KeyEvent.KEYCODE_DPAD_DOWN: direction = 1; break;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_BUTTON_A:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE: direction = 0; break;
            default: return super.dispatchKeyEvent(event);
        }
        String page = web.getUrl();
        if (page == null || !isTikTok(Uri.parse(page))) {
            return super.dispatchKeyEvent(event);
        }
        if (event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled()) {
            web.evaluateJavascript("(() => { const direction = " + direction + ";\n" + remoteScript + "})()", result -> {
                if (!isFinishing() && web != null && web.hasFocus() && "\"toolbar\"".equals(result)) {
                    search.requestFocus();
                }
            });
        }
        return true;
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("query", query);
        if (web != null) web.saveState(state);
    }

    @Override protected void onPause() {
        if (web != null) {
            web.evaluateJavascript(PAUSE, null);
            web.onPause();
        }
        super.onPause();
    }

    @Override protected void onResume() {
        super.onResume();
        if (web != null) web.onResume();
    }

    @Override protected void onDestroy() {
        if (web != null) {
            ((android.view.ViewGroup) web.getParent()).removeView(web);
            web.destroy();
            web = null;
        }
        super.onDestroy();
    }
}
