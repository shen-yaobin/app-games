package cn.binbot.gamesapk

import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.ValueCallback
import android.widget.FrameLayout
import androidx.appcompat.app.AppCompatActivity
import com.cefrium.CefriumBrowser
import com.cefrium.CefriumLoadError
import com.cefrium.CefriumNavigationClient
import com.cefrium.CefriumNavigationRequest
import com.cefrium.CefriumRequestChange
import com.cefrium.CefriumResourceInterceptor
import com.cefrium.CefriumSslError
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot

class MainActivity : AppCompatActivity() {

    private lateinit var browserHost: FrameLayout
    private var browser: CefriumBrowser? = null
    private lateinit var errorPanel: View
    private lateinit var errorText: android.widget.TextView
    private lateinit var retryButton: View
    private var bridgeReady = false
    private var pageMode: String = "catalog"
    private var isCatalog = true
    private var errorVisible = false
    private var mainFrameFailed = false
    private var failedUrl: String? = null

    private var leftX = 0f
    private var leftY = 0f
    private var rightX = 0f
    private var rightY = 0f
    private var hatX = 0f
    private var hatY = 0f

    private val heldDigital = mutableSetOf<String>()
    private var aHeld = false
    private var cursorRafPosted = false

    private val catalogUrl = "https://binbot.cn/play/games/"

    private val tickRunnable = object : Runnable {
        override fun run() {
            applyAnalog()
            if (needsAnalogTick()) {
                browserHost.postDelayed(this, 16L)
            } else {
                cursorRafPosted = false
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enterImmersive()

        setContentView(R.layout.activity_main)
        browserHost = findViewById(R.id.browser_host)
        errorPanel = findViewById(R.id.error_panel)
        errorText = findViewById(R.id.error_message)
        retryButton = findViewById(R.id.retry)
        retryButton.setOnClickListener { retry() }

        try {
            val created = CefriumBrowser.createWithSurface(this)
            browser = created
            val surface = created.surfaceContainer
            (surface.parent as? ViewGroup)?.removeView(surface)
            browserHost.addView(
                surface,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
            created.setBackgroundColor(0xFF05070C.toInt())
            created.setNavigationClient(navigationClient)
            created.setResourceInterceptor(resourceInterceptor)
            created.loadUrl(catalogUrl)
            surface.requestFocus()
        } catch (error: Throwable) {
            Log.e(TAG, "Cefrium failed to start", error)
            showError(catalogUrl)
        }
    }

    private val navigationClient = object : CefriumNavigationClient {
        override fun onBeforeNavigate(
            browser: CefriumBrowser,
            request: CefriumNavigationRequest
        ): Boolean {
            if (!request.isForMainFrame) return false
            return handleNav(request.url)
        }

        override fun onLoadStart(browser: CefriumBrowser, url: String) {
            if (errorVisible) return
            mainFrameFailed = false
            bridgeReady = false
            isCatalog = isCatalogUrl(url)
        }

        override fun onLoadingStateChanged(
            browser: CefriumBrowser,
            loading: Boolean,
            canGoBack: Boolean,
            canGoForward: Boolean
        ) {
            if (loading || errorVisible || mainFrameFailed) return
            val url = browser.url?.takeIf { it.isNotBlank() } ?: return
            hideError()
            injectBridge(url)
        }

        override fun onLoadError(browser: CefriumBrowser, error: CefriumLoadError) {
            showError(error.failedUrl)
        }

        override fun onSslError(
            browser: CefriumBrowser,
            error: CefriumSslError,
            callback: CefriumBrowser.SslErrorCallback
        ) {
            callback.cancel()
            showError(error.url)
        }
    }

    private val resourceInterceptor = object : CefriumResourceInterceptor {
        override fun onBeforeSendRequest(
            request: CefriumBrowser.ResourceRequest
        ): CefriumRequestChange? {
            val upgraded = upgradeBinbotHttps(request.url)
            if (upgraded == request.url) return null
            return CefriumRequestChange().redirectTo(upgraded)
        }
    }

    private fun handleNav(url: String): Boolean {
        if (url.isEmpty()) return true
        val upgraded = upgradeBinbotHttps(url)
        if (upgraded != url) {
            loadPage(upgraded)
            return true
        }
        val scheme = Uri.parse(url).scheme?.lowercase(Locale.US)
        if (scheme == "https" || scheme == "about" || scheme == "data" ||
            scheme == "javascript" || scheme == "blob"
        ) {
            return false
        }
        if (scheme == "http") showError(url)
        return true
    }

    private fun isBinbotHost(host: String?): Boolean {
        val h = host?.lowercase(Locale.US) ?: return false
        return h == "binbot.cn" || h.endsWith(".binbot.cn")
    }

    private fun upgradeBinbotHttps(url: String): String {
        val uri = Uri.parse(url)
        if (!uri.scheme.equals("http", ignoreCase = true)) return url
        if (!isBinbotHost(uri.host)) return url
        return uri.buildUpon().scheme("https").build().toString()
    }

    private fun isCatalogUrl(url: String): Boolean {
        val uri = Uri.parse(url)
        val scheme = uri.scheme?.lowercase(Locale.US)
        if (scheme != "https" && scheme != "http") return false
        if (!isBinbotHost(uri.host)) return false
        val trimmed = (uri.path ?: return false).trimEnd('/')
        return trimmed.endsWith("/games") || trimmed.endsWith("/games/index.html")
    }

    private fun showError(url: String?) {
        mainFrameFailed = true
        bridgeReady = false
        failedUrl = url
        val catalog = url.isNullOrEmpty() || isCatalogUrl(url)
        errorText.setText(if (catalog) R.string.load_error_catalog else R.string.load_error_page)
        errorVisible = true
        errorPanel.visibility = View.VISIBLE
        retryButton.post { retryButton.requestFocus() }
    }

    private fun hideError() {
        errorVisible = false
        errorPanel.visibility = View.GONE
        browser?.surfaceContainer?.requestFocus()
    }

    private fun retry() {
        loadPage(upgradeBinbotHttps(failedUrl ?: catalogUrl))
    }

    private fun loadPage(url: String) {
        clearAllHeld()
        mainFrameFailed = false
        failedUrl = null
        hideError()
        val engine = browser
        if (engine == null) {
            showError(url)
            return
        }
        engine.loadUrl(url)
    }

    private fun isConfirmKey(keyCode: Int): Boolean {
        return keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
            keyCode == KeyEvent.KEYCODE_ENTER ||
            keyCode == KeyEvent.KEYCODE_BUTTON_A ||
            keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER ||
            keyCode == KeyEvent.KEYCODE_SPACE
    }

    private fun injectBridge(url: String) {
        isCatalog = isCatalogUrl(url)

        val js = try {
            assets.open("bridge.js").bufferedReader().use { it.readText() }
        } catch (e: Exception) {
            "console.error('bridge missing');"
        }
        val engine = browser ?: return
        engine.evaluateJavaScript(js, ValueCallback {
            bridgeReady = true
            engine.evaluateJavaScript("navigator.userAgent", ValueCallback { ua ->
                Log.i(TAG, "userAgent=$ua")
            })
            engine.evaluateJavaScript(
                "(function(){try{return JSON.stringify({c:window.__tvBridge&&window.__tvBridge.isCatalog(),m:window.__tvBridge&&window.__tvBridge.mode(),g:window.__tvBridge&&window.__tvBridge.gameId()})}catch(e){return '{}'};})()"
            , ValueCallback { raw ->
                val cleaned = raw?.trim('"')?.replace("\\\"", "\"") ?: "{}"
                pageMode = Regex("\"m\":\"([^\"]+)\"").find(cleaned)?.groupValues?.getOrNull(1) ?: pageMode
                val c = Regex("\"c\":(true|false)").find(cleaned)?.groupValues?.getOrNull(1)
                if (c != null) isCatalog = c == "true"
                ensureAnalogLoop()
            })
        })
    }

    private fun enterImmersive() {
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility =
            (View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) enterImmersive()
    }

    override fun onBackPressed() {
        if (errorVisible) {
            val url = failedUrl
            if (url.isNullOrEmpty() || isCatalogUrl(url)) {
                @Suppress("DEPRECATION")
                super.onBackPressed()
            } else {
                goCatalog()
            }
            return
        }
        if (!isCatalog) {
            goCatalog()
            return
        }
        @Suppress("DEPRECATION")
        super.onBackPressed()
    }

    private fun goCatalog() {
        loadPage(catalogUrl)
    }

    private fun eval(script: String) {
        if (!bridgeReady) return
        browser?.evaluateJavaScript(script)
    }

    private fun call(fn: String) {
        eval("try{window.__tvBridge&&window.__tvBridge.$fn}catch(e){}")
    }

    /* ---------------- Keys ---------------- */

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val action = event.action
        val keyCode = event.keyCode
        val down = action == KeyEvent.ACTION_DOWN
        val up = action == KeyEvent.ACTION_UP

        // Let volume through
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN ||
            keyCode == KeyEvent.KEYCODE_VOLUME_MUTE
        ) {
            return super.dispatchKeyEvent(event)
        }

        // Back / B
        if (keyCode == KeyEvent.KEYCODE_BACK || keyCode == KeyEvent.KEYCODE_BUTTON_B) {
            if (down && event.repeatCount == 0) {
                val failed = failedUrl
                if (errorVisible && (failed.isNullOrEmpty() || isCatalogUrl(failed))) {
                    finish()
                } else if (errorVisible || !isCatalog) {
                    goCatalog()
                } else {
                    finish()
                }
            }
            return true
        }

        if (errorVisible) {
            if (down && event.repeatCount == 0 && isConfirmKey(keyCode)) retry()
            return true
        }

        if (!bridgeReady) return super.dispatchKeyEvent(event)

        if (isCatalog) {
            if (down && event.repeatCount == 0) {
                when (keyCode) {
                    KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_BUTTON_1 -> call("catalogMove(0,-1)")
                    KeyEvent.KEYCODE_DPAD_DOWN -> call("catalogMove(0,1)")
                    KeyEvent.KEYCODE_DPAD_LEFT -> call("catalogMove(-1,0)")
                    KeyEvent.KEYCODE_DPAD_RIGHT -> call("catalogMove(1,0)")
                    KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER,
                    KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_NUMPAD_ENTER,
                    KeyEvent.KEYCODE_SPACE -> call("catalogOk()")
                    else -> return super.dispatchKeyEvent(event)
                }
                return true
            }
            return true
        }

        // In-game
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> {
                if (down || up) digitalDir("ArrowUp", "ArrowUp", down)
                return true
            }
            KeyEvent.KEYCODE_DPAD_DOWN -> {
                if (down || up) digitalDir("ArrowDown", "ArrowDown", down)
                return true
            }
            KeyEvent.KEYCODE_DPAD_LEFT -> {
                if (down || up) digitalDir("ArrowLeft", "ArrowLeft", down)
                return true
            }
            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                if (down || up) digitalDir("ArrowRight", "ArrowRight", down)
                return true
            }
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_NUMPAD_ENTER, KeyEvent.KEYCODE_SPACE -> {
                if (event.repeatCount == 0 && (down || up)) handlePrimary(down)
                return true
            }
            KeyEvent.KEYCODE_BUTTON_X -> {
                // collide: start duo / secondary
                if (down && event.repeatCount == 0) {
                    eval("try{window.__tvBridge.key('Digit1','1',true);window.__tvBridge.key('Digit1','1',false)}catch(e){}")
                }
                return true
            }
            KeyEvent.KEYCODE_BUTTON_Y -> {
                if (pageMode == "collide") {
                    // Menu: Y starts solo (Digit2). In match: hold Y = P2 fire (Enter).
                    if (down && event.repeatCount == 0) {
                        eval("try{window.__tvBridge.key('Digit2','2',true);window.__tvBridge.key('Digit2','2',false)}catch(e){}")
                    }
                    if (down || up) eval("try{window.__tvBridge.setHeld('Enter','Enter',$down)}catch(e){}")
                } else if (down && event.repeatCount == 0) {
                    eval("try{window.__tvBridge.key('Digit2','2',true);window.__tvBridge.key('Digit2','2',false)}catch(e){}")
                }
                return true
            }
            KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_MENU -> {
                if (down && event.repeatCount == 0) {
                    eval("try{window.__tvBridge.key('KeyR','r',true);window.__tvBridge.key('KeyR','r',false)}catch(e){}")
                }
                return true
            }
            KeyEvent.KEYCODE_BUTTON_START -> {
                if (down && event.repeatCount == 0) {
                    eval("try{window.__tvBridge.key('Escape','Escape',true);window.__tvBridge.key('Escape','Escape',false)}catch(e){}")
                }
                return true
            }
        }

        return super.dispatchKeyEvent(event)
    }

    private fun digitalDir(code: String, key: String, down: Boolean) {
        when (pageMode) {
            "wasd_mouse", "slip", "collide" -> {
                val map = mapOf(
                    "ArrowUp" to ("KeyW" to "w"),
                    "ArrowDown" to ("KeyS" to "s"),
                    "ArrowLeft" to ("KeyA" to "a"),
                    "ArrowRight" to ("KeyD" to "d")
                )
                val pair = map[code] ?: (code to key)
                eval("try{window.__tvBridge.setHeld('${pair.first}','${pair.second}',$down)}catch(e){}")
            }
            else -> {
                eval("try{window.__tvBridge.setHeld('$code','$key',$down)}catch(e){}")
            }
        }
        if (down) heldDigital.add(code) else heldDigital.remove(code)
    }

    private fun handlePrimary(down: Boolean) {
        aHeld = down
        when (pageMode) {
            "hook" -> call("space($down)")
            "slip" -> {
                if (down) call("shift(true)") else call("shift(false)")
                // also click for menus
                if (down) call("mousePress(true)") else call("mousePress(false)")
            }
            "snake" -> call("space($down)")
            "refract" -> call("mousePress($down)")
            "wasd_mouse" -> {
                // Space starts game; also click
                call("space($down)")
                if (down) call("tap()")
            }
            "collide" -> call("space($down)")
            "arrows" -> {
                if (down) {
                    eval("try{window.__tvBridge.key('Space',' ',true);window.__tvBridge.key('Space',' ',false);window.__tvBridge.key('Enter','Enter',true);window.__tvBridge.key('Enter','Enter',false)}catch(e){}")
                }
            }
            else -> call("space($down)")
        }
        ensureAnalogLoop()
    }

    /* ---------------- Analog sticks ---------------- */

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if (event.source and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK &&
            event.action == MotionEvent.ACTION_MOVE
        ) {
            leftX = axis(event, MotionEvent.AXIS_X)
            leftY = axis(event, MotionEvent.AXIS_Y)
            rightX = axis(event, MotionEvent.AXIS_Z).takeIf { abs(it) > 0.01f }
                ?: axis(event, MotionEvent.AXIS_RX)
            rightY = axis(event, MotionEvent.AXIS_RZ).takeIf { abs(it) > 0.01f }
                ?: axis(event, MotionEvent.AXIS_RY)
            // Some pads use AXIS_RZ for right Y already handled
            if (abs(rightX) < 0.01f && abs(rightY) < 0.01f) {
                rightX = axis(event, MotionEvent.AXIS_RX)
                rightY = axis(event, MotionEvent.AXIS_RY)
            }
            hatX = axis(event, MotionEvent.AXIS_HAT_X)
            hatY = axis(event, MotionEvent.AXIS_HAT_Y)
            ensureAnalogLoop()
            return true
        }
        return super.onGenericMotionEvent(event)
    }

    private fun axis(event: MotionEvent, axis: Int): Float {
        val v = event.getAxisValue(axis)
        return if (abs(v) < 0.25f) 0f else v
    }

    private fun needsAnalogTick(): Boolean {
        return hypot(leftX.toDouble(), leftY.toDouble()) > 0.01 ||
            hypot(rightX.toDouble(), rightY.toDouble()) > 0.01 ||
            abs(hatX) > 0.01f || abs(hatY) > 0.01f || aHeld
    }

    private fun ensureAnalogLoop() {
        if (!cursorRafPosted && needsAnalogTick()) {
            cursorRafPosted = true
            browserHost.post(tickRunnable)
        }
    }

    private var lastHatX = 0f
    private var lastHatY = 0f
    private var catalogStickArmed = true
    private var lastCatalogStickMs = 0L

    private fun applyAnalog() {
        if (!bridgeReady) return

        // Hat as D-pad edges
        if (isCatalog) {
            val now = System.currentTimeMillis()
            fun pulse(dx: Int, dy: Int) {
                if (catalogStickArmed || now - lastCatalogStickMs > 220) {
                    call("catalogMove($dx,$dy)")
                    catalogStickArmed = false
                    lastCatalogStickMs = now
                }
            }
            when {
                hatX < -0.5f || leftX < -0.55f -> pulse(-1, 0)
                hatX > 0.5f || leftX > 0.55f -> pulse(1, 0)
                hatY < -0.5f || leftY < -0.55f -> pulse(0, -1)
                hatY > 0.5f || leftY > 0.55f -> pulse(0, 1)
                else -> catalogStickArmed = true
            }
            return
        }

        // Digital from left stick / hat for movement games
        fun stickToHeld(x: Float, y: Float, mapWasd: Boolean) {
            val codes = if (mapWasd) {
                listOf(
                    Triple(x < -0.45f, "KeyA", "a"),
                    Triple(x > 0.45f, "KeyD", "d"),
                    Triple(y < -0.45f, "KeyW", "w"),
                    Triple(y > 0.45f, "KeyS", "s")
                )
            } else {
                listOf(
                    Triple(x < -0.45f, "ArrowLeft", "ArrowLeft"),
                    Triple(x > 0.45f, "ArrowRight", "ArrowRight"),
                    Triple(y < -0.45f, "ArrowUp", "ArrowUp"),
                    Triple(y > 0.45f, "ArrowDown", "ArrowDown")
                )
            }
            for ((on, code, key) in codes) {
                eval("try{window.__tvBridge.setHeld('$code','$key',$on)}catch(e){}")
            }
        }

        val lx = if (abs(hatX) > abs(leftX)) hatX else leftX
        val ly = if (abs(hatY) > abs(leftY)) hatY else leftY

        when (pageMode) {
            "wasd_mouse" -> {
                stickToHeld(lx, ly, true)
                val speed = 14f
                if (abs(rightX) > 0.01f || abs(rightY) > 0.01f) {
                    eval("try{window.__tvBridge.mouseMove(${rightX * speed},${rightY * speed})}catch(e){}")
                }
            }
            "collide" -> {
                stickToHeld(lx, ly, true)
                // right stick -> P2 arrows
                val codes = listOf(
                    Triple(rightX < -0.45f, "ArrowLeft", "ArrowLeft"),
                    Triple(rightX > 0.45f, "ArrowRight", "ArrowRight"),
                    Triple(rightY < -0.45f, "ArrowUp", "ArrowUp"),
                    Triple(rightY > 0.45f, "ArrowDown", "ArrowDown")
                )
                for ((on, code, key) in codes) {
                    eval("try{window.__tvBridge.setHeld('$code','$key',$on)}catch(e){}")
                }
            }
            "slip" -> {
                stickToHeld(lx, ly, true)
                val speed = 12f
                if (abs(rightX) > 0.01f || abs(rightY) > 0.01f) {
                    eval("try{window.__tvBridge.mouseMove(${rightX * speed},${rightY * speed})}catch(e){}")
                }
            }
            "snake" -> {
                val sx = if (abs(rightX) + abs(rightY) > abs(lx) + abs(ly)) rightX else lx
                val sy = if (abs(rightX) + abs(rightY) > abs(lx) + abs(ly)) rightY else ly
                val speed = 16f
                if (abs(sx) > 0.01f || abs(sy) > 0.01f) {
                    eval("try{window.__tvBridge.mouseMove(${sx * speed},${sy * speed})}catch(e){}")
                }
            }
            "refract" -> {
                val speed = 12f
                val sx = if (abs(rightX) + abs(rightY) > abs(lx) + abs(ly)) rightX else lx
                val sy = if (abs(rightX) + abs(rightY) > abs(lx) + abs(ly)) rightY else ly
                if (abs(sx) > 0.01f || abs(sy) > 0.01f) {
                    eval("try{window.__tvBridge.mouseMove(${sx * speed},${sy * speed})}catch(e){}")
                }
                // left/right on hat while not moving cursor much -> rotate via keys already from dpad
            }
            "arrows", "hook" -> {
                if (pageMode == "arrows") stickToHeld(lx, ly, false)
                // hook ignores stick
            }
            else -> stickToHeld(lx, ly, false)
        }
    }

    private fun clearAllHeld() {
        aHeld = false
        heldDigital.clear()
        leftX = 0f; leftY = 0f; rightX = 0f; rightY = 0f; hatX = 0f; hatY = 0f
        eval("try{window.__tvBridge&&window.__tvBridge.clearHeld()}catch(e){}")
    }

    override fun onPause() {
        super.onPause()
        clearAllHeld()
        browser?.onPause()
    }

    override fun onResume() {
        super.onResume()
        browser?.onResume()
        enterImmersive()
    }

    override fun onDestroy() {
        browser?.close()
        browser = null
        super.onDestroy()
    }

    companion object {
        private const val TAG = "GamesChromium"
    }
}
