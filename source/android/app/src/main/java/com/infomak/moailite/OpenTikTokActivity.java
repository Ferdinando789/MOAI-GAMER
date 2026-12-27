package com.infomak.moailite;

import android.app.Activity;
import android.app.AlertDialog;
import android.net.Uri;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.WindowManager;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** TikTok's web player with OpenTikTok-inspired remote control navigation. */
public final class OpenTikTokActivity extends Activity {
    private static final String FEED = "https://www.tiktok.com/foryou";
    private static final String PAUSE = "document.querySelectorAll('video').forEach(v => v.pause());";
    private WebView web;
    private String remoteScript;

    @Override protected void onCreate(Bundle state) {
        Appearance.theme(this);
        super.onCreate(state);
        ScreenCalibration.fullscreen(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        try (InputStream input = getAssets().open("opentiktok/remote.js")) {
            remoteScript = new String(AppUpdates.readLimited(input, 16384), StandardCharsets.UTF_8);
            web = new WebView(this);
        } catch (Exception error) {
            Toast.makeText(this, "OpenTikTok necesita Android System WebView actualizado.", Toast.LENGTH_LONG).show();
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
                    new AlertDialog.Builder(OpenTikTokActivity.this)
                        .setTitle("OpenTikTok")
                        .setMessage("No se pudo abrir TikTok. Revisá la conexión y volvé a intentar.")
                        .setPositiveButton("Reintentar", (dialog, which) -> view.loadUrl(FEED))
                        .setNegativeButton("Volver", (dialog, which) -> finish())
                        .show();
                }
            }
        });
        setContentView(web);
        web.requestFocus();
        if (state == null || web.restoreState(state) == null) web.loadUrl(FEED);
    }

    private static boolean isTikTok(Uri url) {
        String host = url.getHost();
        return "https".equals(url.getScheme()) && host != null &&
            (host.equals("tiktok.com") || host.endsWith(".tiktok.com"));
    }

    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        if (web == null) return super.dispatchKeyEvent(event);
        int key = event.getKeyCode();
        if (key == KeyEvent.KEYCODE_BACK) {
            if (event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled()) finish();
            return true;
        }
        int direction;
        switch (key) {
            case KeyEvent.KEYCODE_DPAD_LEFT: direction = -2; break;
            case KeyEvent.KEYCODE_DPAD_RIGHT: direction = 2; break;
            case KeyEvent.KEYCODE_DPAD_UP: direction = -1; break;
            case KeyEvent.KEYCODE_DPAD_DOWN: direction = 1; break;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE: direction = 0; break;
            default: return super.dispatchKeyEvent(event);
        }
        String page = web.getUrl();
        if (page == null || !isTikTok(Uri.parse(page))) {
            return super.dispatchKeyEvent(event);
        }
        if (event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled()) {
            web.evaluateJavascript("(() => { const direction = " + direction + "; const feed = /^(?:\\/|\\/foryou\\/?)$/.test(location.pathname);\n" + remoteScript + "})()", null);
        }
        return true;
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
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
