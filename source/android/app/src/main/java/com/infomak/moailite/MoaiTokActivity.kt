package com.infomak.moailite

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Dialog
import android.content.res.ColorStateList
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.webkit.UserAgentMetadata
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature

/**
 * TikTok on the TV: the desktop website, full screen, driven by the remote.
 *
 * TikTok shut its own TV app down in 2025, but its desktop site already plays the feed in a landscape
 * layout and takes Up/Down for the next and previous video. So this is a WebView that passes as desktop
 * Chrome, and assets/tv.js makes the page work like a TV app: no header or mouse controls, and a focus
 * ring the remote moves over buttons, pop-ups and TikTok's menu. Signing in uses TikTok's QR page,
 * scanned with the phone.
 */
class MoaiTokActivity : Activity() {
    private lateinit var web: WebView
    private lateinit var hint: TextView
    private lateinit var loading: View
    private lateinit var bar: HorizontalScrollView
    private lateinit var barActions: LinearLayout
    private var searchTerm = ""
    private var resultsUrl: String? = null

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        Appearance.theme(this)
        super.onCreate(savedInstanceState)
        ScreenCalibration.fullscreen(this)
        searchTerm = savedInstanceState?.getString("tvQuery").orEmpty()
        resultsUrl = savedInstanceState?.getString("tvResults")
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        web = WebView(this).apply {
            setBackgroundColor(Color.BLACK)
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.cacheMode = WebSettings.LOAD_DEFAULT
            passAsDesktopChrome(settings)
            webChromeClient = WebChromeClient()
        }
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(web, true)
        }
        // Search gets first choice of remote keys, then the feed and the site.
        val scripts = listOf("control.js", "lean.js", "tv.js").map { name ->
            assets.open("moaitok/$name").bufferedReader().use { it.readText() }
        }
        val earlyScripts = WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)
        if (earlyScripts) {
            for (script in scripts) {
                WebViewCompat.addDocumentStartJavaScript(web, script, setOf("https://*.tiktok.com", "https://tiktok.com"))
            }
        }
        web.webViewClient = TikTokClient(if (earlyScripts) emptyList() else scripts)
        // The scripts say when the feed is playing (or a page without videos has loaded). lean.js says
        // "starting" as it hands the first video to the player, with its first frame due a moment later.
        if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
            WebViewCompat.addWebMessageListener(web, "falconApp", setOf("https://*.tiktok.com")) { _, message, _, mainFrame, _ ->
                val data = message.data ?: return@addWebMessageListener
                if (mainFrame && data.startsWith("slider:")) {
                    val coords = data.substringAfter(':').split(',')
                    val x = coords.getOrNull(0)?.toIntOrNull() ?: return@addWebMessageListener
                    val y = coords.getOrNull(1)?.toIntOrNull() ?: return@addWebMessageListener
                    if (x in 0..10000 && y in 0..10000 && hasWindowFocus() &&
                        pointer.visibility != View.VISIBLE && bar.visibility != View.VISIBLE) {
                        ready()
                        startPointer(x / 10000f, y / 10000f)
                    }
                    return@addWebMessageListener
                }
                if (data == "sliderGone") {
                    if (mainFrame && automaticPointer) stopPointer()
                    return@addWebMessageListener
                }
                when (data) {
                    "toolbar" -> if (mainFrame && web.hasFocus() && !isFinishing &&
                        pointer.visibility != View.VISIBLE && bar.visibility != View.VISIBLE) toggleBar()
                    "starting" -> loading.postDelayed(::ready, FIRST_FRAME_MS)
                    else -> ready()
                }
            }
        }

        hint = TextView(this).apply {
            text = getString(R.string.moaitok_help)
            menuTypography(16f)
            setTextColor(MENU_TEXT)
            background = roundedSurface(MENU_PANEL, 18, MENU_BORDER)
            setPadding(dp(18), dp(10), dp(18), dp(10))
            gravity = Gravity.CENTER
            alpha = 0f
        }
        // Until the first video plays: the logo and two circling dots, instead of a blank page loading.
        loading = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.BLACK)
            addView(TextView(this@MoaiTokActivity).apply {
                text = getString(R.string.moaitok_name)
                setTextColor(Color.WHITE)
                typeface = Typeface.create("sans-serif", Typeface.BOLD)
                textSize = 40f
                gravity = Gravity.CENTER_VERTICAL
                setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.moaitok_splash_mark, 0, 0, 0)
                compoundDrawablePadding = dp(16)
            })
            addView(MoaiTokLoadingDots(this@MoaiTokActivity), LinearLayout.LayoutParams(dp(72), dp(28)).apply { topMargin = dp(36) })
        }
        setContentView(FrameLayout(this).apply {
            addView(web)
            addView(hint, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.CENTER_HORIZONTAL,
            ).apply { topMargin = dp(44) })
            addView(loading)
            addView(pointer, FrameLayout.LayoutParams(dp(40), dp(40)))
            barActions = LinearLayout(this@MoaiTokActivity).apply {
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(8), dp(8), dp(8), dp(8))
            }
            bar = HorizontalScrollView(this@MoaiTokActivity).apply {
                visibility = View.GONE
                isHorizontalScrollBarEnabled = false
                descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
                background = roundedSurface(MENU_PANEL, 18, MENU_BORDER)
                clipToOutline = true
                addView(barActions, FrameLayout.LayoutParams(-2, -2))
            }
            addView(bar, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply {
                topMargin = dp(18)
                marginStart = dp(24)
                marginEnd = dp(24)
            })
            action("Buscar", searchIcon = true) { search() }
            puzzleButton = action("Rompecabezas") { startPointer() }
            action("Para vos") { resultsUrl = null; web.loadUrl(FEED_URL) }
            action("Me gusta") { web.evaluateJavascript("window.falconTv?.controls()", null) }
            action("Más") { web.evaluateJavascript("window.falconTv?.menu()", null) }
            action("Ingresar") { web.loadUrl("https://www.tiktok.com/login/qrcode") }
            action("Volver") { back() }
            action("Salir") { finish() }
        })
        ScreenCalibration.apply(this, web.parent as View)
        loading.postDelayed(::ready, LOADING_MAX_MS)

        web.requestFocus()
        if (savedInstanceState == null || web.restoreState(savedInstanceState) == null) web.loadUrl(FEED_URL)
    }

    /** Lifts the loading screen (once), then shows the remote tips for a few seconds. */
    private fun ready() {
        if (loading.visibility != View.VISIBLE || loading.tag != null) return
        loading.tag = "leaving"
        loading.animate().alpha(0f).setDuration(220).withEndAction {
            loading.visibility = View.GONE
            (loading as LinearLayout).removeAllViews()
        }
        hint.animate().alpha(1f).setStartDelay(400)
        hint.postDelayed({ hint.animate().alpha(0f).withEndAction { hint.visibility = View.GONE } }, HINT_MS)
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    /**
     * Desktop Chrome on Windows, at the WebView's own Chrome version, in the user agent and in its client
     * hints alike. As an Android WebView, TikTok serves the mobile site, which only pushes the app.
     */
    private fun passAsDesktopChrome(settings: WebSettings) {
        val full = CHROME_VERSION.find(settings.userAgentString)?.groupValues?.get(1) ?: "130.0.0.0"
        val major = full.substringBefore('.')
        settings.userAgentString = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/$major.0.0.0 Safari/537.36"
        if (WebViewFeature.isFeatureSupported(WebViewFeature.USER_AGENT_METADATA)) {
            fun brand(name: String, version: String) =
                UserAgentMetadata.BrandVersion.Builder().setBrand(name).setMajorVersion(version.substringBefore('.'))
                    .setFullVersion(version).build()
            WebSettingsCompat.setUserAgentMetadata(settings, UserAgentMetadata.Builder()
                .setBrandVersionList(listOf(brand("Chromium", full), brand("Google Chrome", full), brand("Not.A/Brand", "99.0.0.0")))
                .setFullVersion(full)
                .setPlatform("Windows")
                .setPlatformVersion("15.0.0")
                .setArchitecture("x86")
                .setBitness(64)
                .setModel("")
                .setMobile(false)
                .setWow64(false)
                .build())
        }
    }

    private fun roundedSurface(fill: Int, radius: Int, border: Int, stroke: Int = 1) =
        GradientDrawable().apply {
            cornerRadius = dp(radius).toFloat()
            setColor(fill)
            setStroke(dp(stroke), border)
        }

    private fun TextView.menuTypography(size: Float) {
        textSize = size
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }

    private fun menuButton(label: String, primary: Boolean = false, run: () -> Unit) =
        TextView(this).apply {
            id = View.generateViewId()
            text = label
            menuTypography(16f)
            isFocusable = true
            gravity = Gravity.CENTER
            setSingleLine()
            minHeight = dp(44)
            setPadding(dp(12), dp(6), dp(12), dp(6))
            setTextColor(MENU_TEXT)
            background = StateListDrawable().apply {
                addState(intArrayOf(android.R.attr.state_focused), roundedSurface(MENU_FOCUS, 12, MENU_ACCENT, 2))
                addState(intArrayOf(), roundedSurface(if (primary) MENU_FOCUS else MENU_BUTTON, 12, MENU_BORDER))
            }
            setOnClickListener { run() }
        }

    private fun action(label: String, searchIcon: Boolean = false, run: () -> Unit): TextView {
        val button = menuButton(label, primary = searchIcon) { closeBar(); run() }
        button.nextFocusUpId = button.id
        button.nextFocusDownId = button.id
        if (searchIcon) {
            button.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.moaitok_search, 0, 0, 0)
            button.compoundDrawablePadding = dp(7)
            button.compoundDrawableTintList = ColorStateList.valueOf(MENU_ACCENT)
        }
        barActions.addView(button, LinearLayout.LayoutParams(-2, -2).apply {
            if (barActions.childCount > 0) marginStart = dp(6)
        })
        return button
    }

    private fun toggleBar(focusPuzzle: Boolean = false) {
        if (bar.visibility == View.VISIBLE) return closeBar()
        hint.visibility = View.GONE
        bar.visibility = View.VISIBLE
        if (focusPuzzle) puzzleButton.requestFocus() else barActions.getChildAt(0).requestFocus()
    }

    private fun closeBar() {
        bar.visibility = View.GONE
        web.requestFocus()
    }

    private fun search() {
        val field = EditText(this).apply {
            id = View.generateViewId()
            hint = "Nombre, tema o cuenta"
            menuTypography(19f)
            setTextColor(MENU_TEXT)
            setHintTextColor(MENU_MUTED)
            background = StateListDrawable().apply {
                addState(intArrayOf(android.R.attr.state_focused), roundedSurface(MENU_BUTTON, 12, MENU_ACCENT, 2))
                addState(intArrayOf(), roundedSurface(MENU_BUTTON, 12, MENU_BORDER))
            }
            backgroundTintList = null
            setPadding(dp(14), dp(10), dp(14), dp(10))
            minHeight = dp(50)
            setSingleLine()
            imeOptions = EditorInfo.IME_ACTION_SEARCH
            setText(searchTerm)
            selectAll()
        }
        val dialog = Dialog(this).apply { requestWindowFeature(Window.FEATURE_NO_TITLE) }
        fun submit() {
            val query = field.text.toString().trim()
            if (query.isEmpty()) {
                field.error = "Escribí algo para buscar"
                return
            }
            searchTerm = query
            val url = Uri.parse("https://www.tiktok.com/search/video").buildUpon()
                .appendQueryParameter("q", query).build().toString()
            resultsUrl = url
            dialog.dismiss()
            web.loadUrl(url)
        }
        field.setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_SEARCH || action == EditorInfo.IME_ACTION_DONE) {
                submit()
                true
            } else false
        }
        val cancel = menuButton("Cancelar") { dialog.dismiss() }
        val submitButton = menuButton("Buscar", primary = true) { submit() }
        cancel.nextFocusRightId = submitButton.id
        submitButton.nextFocusLeftId = cancel.id
        cancel.nextFocusUpId = field.id
        submitButton.nextFocusUpId = field.id
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedSurface(MENU_PANEL, 20, MENU_BORDER)
            setPadding(dp(20), dp(16), dp(20), dp(16))
            addView(TextView(this@MoaiTokActivity).apply {
                text = "Buscar en MoaiTok"
                menuTypography(24f)
                setTextColor(MENU_TEXT)
            })
            addView(field, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
            addView(LinearLayout(this@MoaiTokActivity).apply {
                gravity = Gravity.END
                addView(cancel)
                addView(submitButton, LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(8) })
            }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
        }
        dialog.setContentView(content)
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setGravity(Gravity.TOP or Gravity.CENTER_HORIZONTAL)
            attributes = attributes.apply { y = dp(24) }
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }
        field.requestFocus()
        dialog.show()
        dialog.window?.setLayout(dp(minOf(520, resources.configuration.screenWidthDp - 32)), -2)
        field.post { getSystemService(InputMethodManager::class.java).showSoftInput(field, 0) }
    }

    /** The arrows and OK go to the page as they are; assets/tv.js decides what they do. */
    private val pointer by lazy {
        TextView(this).apply {
            text = "⊕"
            textSize = 26f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setShadowLayer(5f, 0f, 0f, Color.BLACK)
            visibility = View.GONE
        }
    }
    private lateinit var puzzleButton: TextView
    private var backHeld = false
    private val activatePointer = Runnable {
        if (hasWindowFocus() && bar.visibility != View.VISIBLE) {
            backHeld = true
            startPointer()
        }
    }

    private var automaticPointer = false

    private fun startPointer(x: Float? = null, y: Float? = null) {
        automaticPointer = x != null && y != null
        pointer.x = web.x + web.width * (x ?: 0.5f) - dp(40) / 2f
        pointer.y = web.y + web.height * (y ?: 0.5f) - dp(40) / 2f
        pointer.visibility = View.VISIBLE
        val tip = if (automaticPointer) "OK para agarrar · Flechas para mover · OK para soltar"
            else "Flechas para mover · OK para agarrar y soltar · Atrás para salir"
        android.widget.Toast.makeText(this, tip, android.widget.Toast.LENGTH_LONG).show()
    }
    private var pressedAt = 0L

    private fun touch(action: Int) {
        val now = android.os.SystemClock.uptimeMillis()
        if (action == MotionEvent.ACTION_DOWN) pressedAt = now
        val input = MotionEvent.obtain(pressedAt, now, action,
            pointer.x + pointer.width / 2 - web.x,
            pointer.y + pointer.height / 2 - web.y, 0)
        input.source = android.view.InputDevice.SOURCE_TOUCHSCREEN
        web.dispatchTouchEvent(input)
        input.recycle()
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) pressedAt = 0L
        pointer.setTextColor(if (pressedAt == 0L) Color.WHITE else Color.CYAN)
    }

    private fun stopPointer() {
        automaticPointer = false
        if (pressedAt != 0L) touch(MotionEvent.ACTION_CANCEL)
        pointer.visibility = View.GONE
    }

    private fun pointerKey(event: KeyEvent): Boolean {
        val down = event.action == KeyEvent.ACTION_DOWN
        val step = if (event.repeatCount > 4) dp(8) else 2
        var dx = 0
        var dy = 0
        when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> dx = -step
            KeyEvent.KEYCODE_DPAD_RIGHT -> dx = step
            KeyEvent.KEYCODE_DPAD_UP -> dy = -step
            KeyEvent.KEYCODE_DPAD_DOWN -> dy = step
            KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_BUTTON_A -> {
                if (down && event.repeatCount == 0) {
                    touch(if (pressedAt == 0L) MotionEvent.ACTION_DOWN else MotionEvent.ACTION_UP)
                }
                return true
            }
            KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_MENU -> {
                if (event.action == KeyEvent.ACTION_UP) stopPointer()
                return true
            }
            else -> return false
        }
        if (down) {
            val half = pointer.width / 2f
            pointer.x = (pointer.x + dx).coerceIn(web.x - half, web.x + web.width - half - 1)
            pointer.y = (pointer.y + dy).coerceIn(web.y - half, web.y + web.height - half - 1)
            if (pressedAt != 0L) touch(MotionEvent.ACTION_MOVE)
        }
        return true
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_BACK) {
            if (event.action == KeyEvent.ACTION_UP) {
                web.removeCallbacks(activatePointer)
                if (backHeld) {
                    backHeld = false
                    return true
                }
                if (event.isCanceled) return true
            } else if (event.repeatCount == 0 && pointer.visibility != View.VISIBLE && bar.visibility != View.VISIBLE) {
                backHeld = false
                web.postDelayed(activatePointer, 700L)
            }
        }
        if (pointer.visibility == View.VISIBLE && pointerKey(event)) return true
        if (bar.visibility == View.VISIBLE) {
            if (event.keyCode == KeyEvent.KEYCODE_BACK || event.keyCode == KeyEvent.KEYCODE_MENU) {
                if (event.action == KeyEvent.ACTION_UP) closeBar()
                return true
            }
            return super.dispatchKeyEvent(event)
        }
        when (event.keyCode) {
            KeyEvent.KEYCODE_SEARCH -> {
                if (event.action == KeyEvent.ACTION_UP) search()
                return true
            }
            KeyEvent.KEYCODE_MEDIA_REWIND, KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                val seconds = if (event.keyCode == KeyEvent.KEYCODE_MEDIA_REWIND) -10 else 10
                if (event.action == KeyEvent.ACTION_UP) web.evaluateJavascript("window.tvSeek?.($seconds)", null)
                return true
            }
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                if (event.action == KeyEvent.ACTION_UP) web.evaluateJavascript("window.falconTv?.playPause()", null)
                return true
            }
            KeyEvent.KEYCODE_MEDIA_NEXT -> return web.dispatchKeyEvent(remap(event, KeyEvent.KEYCODE_DPAD_DOWN))
            KeyEvent.KEYCODE_MEDIA_PREVIOUS -> return web.dispatchKeyEvent(remap(event, KeyEvent.KEYCODE_DPAD_UP))
            KeyEvent.KEYCODE_MENU -> {
                if (event.action == KeyEvent.ACTION_UP) toggleBar()
                return true
            }
            KeyEvent.KEYCODE_BACK -> {
                if (event.action == KeyEvent.ACTION_UP) toggleBar(focusPuzzle = true)
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    /**
     * Back closes the page's pop-up or menu first (assets/tv.js), then leaves the sign-in page or anything
     * opened from the feed, then the app.
     */
    private fun back() {
        if (path().startsWith("/search")) {
            resultsUrl = null
            web.loadUrl(FEED_URL)
            return
        }
        web.evaluateJavascript("window.falconTv ? falconTv.back() : false") { handled ->
            if (handled != "true") {
                when {
                    path().contains("/video/") && resultsUrl != null -> web.loadUrl(resultsUrl!!)
                    isFeed() -> web.loadUrl(FEED_URL)
                    else -> leave()
                }
            }
        }
    }

    private fun leave() {
        when {
            isLoginPage() -> web.loadUrl(FEED_URL)
            web.canGoBack() && !isFeed() -> web.goBack()
            else -> finish()
        }
    }

    private fun path(): String = web.url?.let { Uri.parse(it).path }.orEmpty()
    private fun isLoginPage() = path().startsWith("/login")
    private fun isFeed() = path().let { it.isEmpty() || it == "/" || it.startsWith("/foryou") }

    private fun remap(event: KeyEvent, keyCode: Int) =
        KeyEvent(event.downTime, event.eventTime, event.action, keyCode, event.repeatCount, event.metaState)

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("tvQuery", searchTerm)
        outState.putString("tvResults", resultsUrl)
        super.onSaveInstanceState(outState)
        web.saveState(outState)
    }

    override fun onResume() {
        super.onResume()
        web.onResume()
        web.evaluateJavascript("window.falconLean?.resume()", null)
    }

    /**
     * Leaving the app stops the sound; WebView alone keeps the video playing in the background. lean.js's
     * videos are out of the page's reach, so it pauses them itself.
     */
    override fun onPause() {
        web.removeCallbacks(activatePointer)
        backHeld = false
        stopPointer()
        web.evaluateJavascript("window.falconLean?.pause(); document.querySelectorAll('video').forEach(v => v.pause())", null)
        web.onPause()
        CookieManager.getInstance().flush()
        super.onPause()
    }

    override fun onDestroy() {
        web.destroy()
        super.onDestroy()
    }

    /** Keeps TikTok inside the app. Anything else (other sites, "open in app" links) is ignored. */
    private class TikTokClient(private val lateScripts: List<String>) : WebViewClient() {
        private fun isTikTok(uri: Uri): Boolean {
            val host = uri.host.orEmpty()
            return uri.scheme == "https" && (host == "tiktok.com" || host.endsWith(".tiktok.com"))
        }

        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) =
            !isTikTok(request.url)

        // Older TV WebViews can only install the remote controls after the page loads.
        override fun onPageFinished(view: WebView, url: String) {
            if (lateScripts.isEmpty() || url != view.url || !isTikTok(Uri.parse(url))) return
            for (script in lateScripts) view.evaluateJavascript(script, null)
        }
    }

    companion object {
        private val MENU_PANEL = 0xFA101B2A.toInt()
        private val MENU_BUTTON = 0xFF1B2A3C.toInt()
        private val MENU_FOCUS = 0xFF143D4B.toInt()
        private val MENU_BORDER = 0xFF425A70.toInt()
        private val MENU_ACCENT = 0xFF62F4E9.toInt()
        private val MENU_TEXT = 0xFFF5FAFF.toInt()
        private val MENU_MUTED = 0xFFBBCADB.toInt()
        private const val FEED_URL = "https://www.tiktok.com/foryou"
        private const val HINT_MS = 6_000L
        private const val LOADING_MAX_MS = 15_000L
        private const val FIRST_FRAME_MS = 900L
        private val CHROME_VERSION = Regex("Chrome/([0-9.]+)")
    }
}
