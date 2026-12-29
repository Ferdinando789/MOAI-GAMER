package com.infomak.moailite;

import android.app.Activity;
import android.app.AlertDialog;
import android.net.Uri;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.WindowManager;
import android.webkit.WebResourceRequest;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.view.Gravity;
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
    private static final int BACK = 3;
    private static final int INITIALIZE = 9;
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
            @Override public void onPageFinished(WebView view, String url) {
                if (web != null && !isFinishing()) control(INITIALIZE);
            }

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

        TextView help = new TextView(this);
        help.setText("↑ ↓ Videos   ·   OK Pausa / Seguir   ·   ← Buscar");
        help.setTextColor(0xffc2d6e5);
        help.setTextSize(14);
        if (getResources().getConfiguration().screenWidthDp >= 720) toolbar.addView(help);

        Button feed = new Button(this);
        feed.setText("Para vos");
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

        // Keep taps on the player from opening profiles or social actions.
        web.setOnTouchListener((view, event) -> {
            String url = web.getUrl();
            if (url != null && Uri.parse(url).getPath().startsWith("/search")) return false;
            if (event.getActionMasked() == android.view.MotionEvent.ACTION_UP) {
                web.requestFocus();
                control(0);
            }
            return true;
        });
        web.setFocusable(true);
        web.setFocusableInTouchMode(true);
        web.setId(View.generateViewId());
        feed.setNextFocusDownId(web.getId());
        search.setNextFocusDownId(web.getId());
        page.addView(toolbar, new LinearLayout.LayoutParams(-1, -2));
        page.addView(web, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(page);
        ScreenCalibration.apply(this, page);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void openSearch() {
        MoaiKeyboard.search(this, "Buscar videos en MoaiTok", query, null, value -> {
            String term = value.trim();
            if (term.isEmpty()) return;
            query = term;
            Uri url = Uri.parse("https://www.tiktok.com/search/video").buildUpon()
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

    private void control(int direction) {
        String page = web.getUrl();
        if (page == null || !isTikTok(Uri.parse(page))) return;
        web.evaluateJavascript("(() => { const direction = " + direction + ";\n" + remoteScript + "})()", result -> {
            if (web == null || isFinishing() || !web.hasFocus()) return;
            if ("\"toolbar\"".equals(result)) search.requestFocus();
            if ("\"feed\"".equals(result)) web.loadUrl(FEED);
            if ("\"results\"".equals(result)) {
                if (!query.isEmpty() && web.canGoBack()) web.goBack();
                else web.loadUrl(FEED);
            }
            if ("\"empty\"".equals(result)) {
                Toast.makeText(this, "Todavía no hay videos disponibles.", Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        if (web == null) return super.dispatchKeyEvent(event);

        int key = event.getKeyCode();
        if (key == KeyEvent.KEYCODE_BACK) {
            if (event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled()) {
                if (!web.hasFocus()) finish();
                else if (web.getUrl() == null || !isTikTok(Uri.parse(web.getUrl()))) search.requestFocus();
                else control(BACK);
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
        if (event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled()) control(direction);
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
