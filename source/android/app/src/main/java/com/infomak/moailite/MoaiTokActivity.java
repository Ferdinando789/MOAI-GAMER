package com.infomak.moailite;

import android.app.Activity;
import android.app.AlertDialog;
import android.net.Uri;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.SpannableString;
import android.text.style.ForegroundColorSpan;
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
import java.util.ArrayList;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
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
    private final ArrayList<String> results = new ArrayList<>();
    private int playing = -1;
    private String selectedPath = "";
    private TextView help;

    private void showFeed() {
        results.clear();
        playing = -1;
        web.loadUrl(FEED);
        web.requestFocus();
    }

    private void showResults() {
        playing = -1;
        Uri url = Uri.parse("https://www.tiktok.com/search/video").buildUpon()
            .appendQueryParameter("q", query).build();
        web.loadUrl(url.toString());
        web.requestFocus();
    }

    private void playResult(int index) {
        if (index < 0 || index >= results.size()) {
            Toast.makeText(this, "Volvé con Atrás para elegir otro video.", Toast.LENGTH_SHORT).show();
            return;
        }
        playing = index;
        selectedPath = Uri.parse(results.get(index)).getEncodedPath();
        web.loadUrl(results.get(index));
        web.requestFocus();
    }

    private void selectResult(String json) {
        try {
            JSONObject selection = new JSONObject(json);
            JSONArray links = selection.getJSONArray("links");
            int index = selection.getInt("index");
            if (links.length() > 200 || index < 0 || index >= links.length()) return;
            ArrayList<String> validated = new ArrayList<>();
            for (int i = 0; i < links.length(); i++) {
                Uri uri = Uri.parse(links.getString(i));
                if (!"https".equals(uri.getScheme()) || !"www.tiktok.com".equals(uri.getAuthority())
                        || !uri.getEncodedPath().matches("/@[^/]+/video/[0-9]+")) return;
                validated.add("https://www.tiktok.com" + uri.getEncodedPath());
            }
            results.clear();
            results.addAll(validated);
            playResult(index);
        } catch (JSONException invalid) {
            Toast.makeText(this, "No se pudo abrir el video.", Toast.LENGTH_SHORT).show();
        }
    }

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
                        .setPositiveButton("Reintentar", (dialog, which) -> view.reload())
                        .setNegativeButton("Volver", (dialog, which) -> finish())
                        .show();
                }
            }
        });
        buildScreen();
        if (state != null) {
            query = state.getString("query", "");
            ArrayList<String> saved = state.getStringArrayList("results");
            if (saved != null) results.addAll(saved);
            playing = state.getInt("playing", -1);
            selectedPath = state.getString("selectedPath", "");
        }
        web.requestFocus();
        if (state == null || web.restoreState(state) == null) showFeed();
    }

    private void styleTab(Button tab) {
        tab.setAllCaps(false);
        tab.setTextSize(16);
        tab.setTypeface(Typeface.DEFAULT_BOLD);
        tab.setMinWidth(dp(104));
        tab.setPadding(dp(18), 0, dp(18), 0);
        GradientDrawable pill = new GradientDrawable();
        pill.setCornerRadius(dp(22));
        tab.setBackground(pill);
        View.OnFocusChangeListener highlight = (view, focused) -> {
            pill.setColor(focused ? 0xff63eadf : 0xff183049);
            tab.setTextColor(focused ? 0xff071322 : 0xfff5f9ff);
        };
        tab.setOnFocusChangeListener(highlight);
        highlight.onFocusChange(tab, false);
    }

    private void buildScreen() {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(0xff09192b);
        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setPadding(dp(24), dp(8), dp(24), dp(8));

        TextView title = new TextView(this);
        SpannableString brand = new SpannableString("MoaiTok");
        brand.setSpan(new ForegroundColorSpan(0xff63eadf), 4, brand.length(), 0);
        title.setText(brand);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(0xfff4f8fe);
        title.setTextSize(25);
        toolbar.addView(title, new LinearLayout.LayoutParams(0, -2, 1));

        Button feed = new Button(this);
        feed.setText("Para vos");
        styleTab(feed);
        feed.setOnClickListener(v -> showFeed());
        toolbar.addView(feed, new LinearLayout.LayoutParams(-2, dp(42)));

        search = new Button(this);
        search.setText("Buscar");
        search.setCompoundDrawablesRelativeWithIntrinsicBounds(android.R.drawable.ic_menu_search, 0, 0, 0);
        styleTab(search);
        search.setCompoundDrawablePadding(dp(6));
        search.setOnClickListener(v -> openSearch());
        LinearLayout.LayoutParams searchLayout = new LinearLayout.LayoutParams(-2, dp(42));
        searchLayout.setMarginStart(dp(8));
        toolbar.addView(search, searchLayout);

        // Keep taps on the player from opening profiles or social actions.
        web.setOnTouchListener((view, event) -> {
            String url = web.getUrl();
            if (url != null && isTikTok(Uri.parse(url)) && Uri.parse(url).getPath().startsWith("/search")) {
                if (event.getActionMasked() == android.view.MotionEvent.ACTION_UP) {
                    web.requestFocus();
                    control(0, event.getX() / Math.max(1, web.getWidth()), event.getY() / Math.max(1, web.getHeight()));
                }
                return true;
            }
            if (event.getActionMasked() == android.view.MotionEvent.ACTION_UP) {
                web.requestFocus();
                control(0);
            }
            return true;
        });
        web.setOnFocusChangeListener((view, focused) -> {
            String url = web.getUrl();
            if (url != null && isTikTok(Uri.parse(url))) {
                web.evaluateJavascript("document.getElementById('moai-grid')?.classList.toggle('away', "
                    + !focused + ")", null);
            }
        });
        web.setFocusable(true);
        web.setFocusableInTouchMode(true);
        web.setId(View.generateViewId());
        feed.setNextFocusDownId(web.getId());
        search.setNextFocusDownId(web.getId());
        page.addView(toolbar, new LinearLayout.LayoutParams(-1, -2));
        page.addView(web, new LinearLayout.LayoutParams(-1, 0, 1));
        help = new TextView(this);
        help.setGravity(Gravity.CENTER);
        help.setTextColor(0xffc2d6e5);
        help.setTextSize(15);
        help.setText("↑ ↓  Videos      ·      OK  Pausa / Seguir      ·      ←  Buscar");
        help.setPadding(dp(8), dp(5), dp(8), dp(7));
        page.addView(help, new LinearLayout.LayoutParams(-1, -2));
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
            results.clear();
            showResults();
        });
    }

    private static boolean isTikTok(Uri url) {
        String host = url.getHost();
        return "https".equals(url.getScheme()) && host != null &&
            (host.equals("tiktok.com") || host.endsWith(".tiktok.com"));
    }

    private void control(int direction) {
        control(direction, -1, -1);
    }

    private void control(int direction, float x, float y) {
        if (playing >= 0) {
            if (direction == -1 || direction == 1) {
                playResult(playing + Integer.signum(direction));
                return;
            }
        }
        String page = web.getUrl();
        if (page == null) return;
        Uri uri = Uri.parse(page);
        if (!isTikTok(uri)) return;
        boolean grid = uri.getPath().startsWith("/search");
        if (direction == BACK && grid) {
            showFeed();
            return;
        }
        if (direction == INITIALIZE) {
            help.setText(grid ? "Flechas  Elegir      ·      OK  Ver video      ·      Atrás  Para vos"
                : playing >= 0 ? "↑ ↓ Videos   ·   ← → 5 s   ·   OK Pausa / Seguir   ·   Atrás Resultados"
                : "↑ ↓ Videos   ·   ← → 5 s   ·   OK Pausa / Seguir   ·   Menú Buscar");
        }
        String selected = results.isEmpty() ? "" : selectedPath;
        String script = "(() => { const direction = " + direction + "; const restore = "
            + JSONObject.quote(selected) + "; const tap = [" + x + "," + y + "];\n" + remoteScript + "})()";
        web.evaluateJavascript(script, result -> {
            if (web == null || isFinishing() || !web.hasFocus() || !page.equals(web.getUrl())) return;
            if (result != null && result.startsWith("{") && grid) selectResult(result);
            else if ("\"toolbar\"".equals(result)) search.requestFocus();
            else if ("\"guest\"".equals(result)) {
                Toast.makeText(this, "TikTok pide una cuenta. Elegí otro video o buscá con la lupa.", Toast.LENGTH_LONG).show();
            } else if ("\"empty\"".equals(result)) {
                Toast.makeText(this, "No hay videos públicos disponibles por ahora.", Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        if (web == null) return super.dispatchKeyEvent(event);

        int key = event.getKeyCode();
        if (key == KeyEvent.KEYCODE_BACK) {
            if (event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled()) {
                if (playing >= 0) showResults();
                else if (!web.hasFocus()) finish();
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
            case KeyEvent.KEYCODE_MEDIA_REWIND:
            case KeyEvent.KEYCODE_DPAD_LEFT: direction = -2; break;
            case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD:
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
        state.putStringArrayList("results", new ArrayList<>(results));
        state.putInt("playing", playing);
        state.putString("selectedPath", selectedPath);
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
