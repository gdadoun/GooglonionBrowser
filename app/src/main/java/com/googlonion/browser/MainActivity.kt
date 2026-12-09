package com.googlonion.browser

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceError
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature
import org.torproject.jni.TorService
import java.util.Locale
import java.util.concurrent.Executor

class MainActivity : Activity() {

    companion object {
        private const val SITE_URL =
    "http://goognwxv24yzkmhrztxjxoeukambxdak7dhs2cqst7rcs3j6fpss6zad.onion/"
    }

    private lateinit var root: LinearLayout
    private lateinit var webView: WebView
    private lateinit var statusText: TextView
    private lateinit var addressText: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var splash: LinearLayout

    private lateinit var backButton: TextView
    private lateinit var forwardButton: TextView
    private lateinit var homeButton: TextView
    private lateinit var reloadButton: TextView

    private var torService: TorService? = null
    private var torBound = false
    private var proxyConfigured = false
    private var pageLoaded = false
    private var configuringProxy = false

    private val handler = Handler(Looper.getMainLooper())
    private val mainExecutor = Executor { command -> runOnUiThread(command) }

    private val checkTor = object : Runnable {
        override fun run() {
            checkTorStatus()
            handler.postDelayed(this, 3000)
        }
    }

    private val torConnection = object : ServiceConnection {

        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            val localBinder = binder as? TorService.LocalBinder
            torService = localBinder?.service

            statusText.text = "Starting secure connection..."
            handler.removeCallbacks(checkTor)
            handler.post(checkTor)
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            torService = null
            proxyConfigured = false
            configuringProxy = false
            pageLoaded = false

            showSplash("Tor connection interrupted. Reconnecting...")
            handler.post(checkTor)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.setFlags(
            WindowManager.LayoutParams.FLAG_FULLSCREEN,
            WindowManager.LayoutParams.FLAG_FULLSCREEN
        )

        window.decorView.systemUiVisibility =
            (View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE)

        createInterface()

        torBound = bindService(
            Intent(this, TorService::class.java),
            torConnection,
            Context.BIND_AUTO_CREATE
        )

        if (!torBound) {
            showSplash("Unable to start Tor.")
        } else {
            handler.post(checkTor)
        }
    }

    private fun isAllowedOnionUrl(url: Uri): Boolean {
        val host = url.host?.lowercase(Locale.ROOT) ?: return false

        return (url.scheme == "http" || url.scheme == "https") &&
            host.endsWith(".onion")
    }

    private fun createInterface() {

        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
        }

        // TOP TOOLBAR
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
            elevation = dp(2).toFloat()
        }

        val topContent = LinearLayout(this).apply {
    orientation = LinearLayout.HORIZONTAL
    gravity = Gravity.CENTER_VERTICAL
    setPadding(dp(12), 0, dp(12), 0)
}

        val logo = ImageView(this).apply {
    setImageResource(R.drawable.logo)
    scaleType = ImageView.ScaleType.FIT_CENTER
}

        topContent.addView(
            logo,
            LinearLayout.LayoutParams(dp(80), dp(80))
        )
val spacer = View(this)
topContent.addView(
    spacer,
    LinearLayout.LayoutParams(0, dp(1), 1f)
)

        val torStatus = TextView(this).apply {
            text = "● Tor"
            textSize = 12f
            setTextColor(Color.rgb(24, 128, 56))
            gravity = Gravity.CENTER
        }

        topContent.addView(
            torStatus,
            LinearLayout.LayoutParams(0, dp(38), 1f)
        )

        topBar.addView(topContent)

        // ADDRESS BAR
        val addressContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = roundedBackground(
                Color.rgb(241, 243, 244),
                dp(28).toFloat()
            )
            setPadding(dp(14), 0, dp(14), 0)
        }

        val lockIcon = TextView(this).apply {
            text = "●"
            textSize = 12f
            setTextColor(Color.rgb(24, 128, 56))
        }

        addressContainer.addView(lockIcon)

        addressText = TextView(this).apply {
            text = "Connecting to Tor..."
            textSize = 13f
            setTextColor(Color.rgb(60, 64, 67))
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            setPadding(dp(10), dp(11), 0, dp(11))
        }

        addressContainer.addView(
            addressText,
            LinearLayout.LayoutParams(0, -2, 1f)
        )

        val addressParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(42)
        ).apply {
            setMargins(dp(14), 0, dp(14), dp(10))
        }

        topBar.addView(addressContainer, addressParams)

        root.addView(
            topBar,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                -2
            )
        )

        // PAGE LOADING INDICATOR
        progressBar = ProgressBar(
            this,
            null,
            android.R.attr.progressBarStyleHorizontal
        ).apply {
            max = 100
            progress = 0
            progressTintList = android.content.res.ColorStateList.valueOf(
                Color.rgb(66, 133, 244)
            )
            progressBackgroundTintList =
                android.content.res.ColorStateList.valueOf(Color.WHITE)
        }

        root.addView(
            progressBar,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(3)
            )
        )

        // WEBVIEW
        webView = WebView(this).apply {

            setBackgroundColor(Color.WHITE)

            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.databaseEnabled = true
            settings.loadsImagesAutomatically = true
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true

            settings.javaScriptCanOpenWindowsAutomatically = true
            settings.setSupportMultipleWindows(true)

            settings.allowFileAccess = false
            settings.allowContentAccess = false

            webViewClient = object : WebViewClient() {

                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    val url = request?.url ?: return true
                    return !isAllowedOnionUrl(url)
                }

                override fun onPageStarted(
                    view: WebView?,
                    url: String?,
                    favicon: android.graphics.Bitmap?
                ) {
                    if (url != null) {
                        updateAddress(url)
                    }

                    pageLoaded = false
                    progressBar.visibility = View.VISIBLE
                    progressBar.progress = 0
                    updateNavigationButtons()
                }

                override fun onPageFinished(
                    view: WebView?,
                    url: String?
                ) {
                    val uri = Uri.parse(url ?: "")

                    if (isAllowedOnionUrl(uri)) {
                        pageLoaded = true
                        addressText.text = uri.host
                        progressBar.progress = 100
                        progressBar.visibility = View.GONE

                        splash.visibility = View.GONE
                        webView.visibility = View.VISIBLE

                        updateNavigationButtons()
                    }
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?
                ) {
                    if (request?.isForMainFrame == true) {
                        pageLoaded = false
                        progressBar.visibility = View.GONE
                        addressText.text = request.url.host ?: "Page unavailable"

                        updateNavigationButtons()

                        // Ordinary page errors do not reset the Tor proxy.
                    }
                }
            }

            webChromeClient = object : WebChromeClient() {

                override fun onProgressChanged(
                    view: WebView?,
                    newProgress: Int
                ) {
                    if (newProgress < 100) {
                        progressBar.visibility = View.VISIBLE
                        progressBar.progress = newProgress
                    } else {
                        progressBar.visibility = View.GONE
                    }
                }

                override fun onCreateWindow(
                    view: WebView?,
                    isDialog: Boolean,
                    isUserGesture: Boolean,
                    resultMsg: android.os.Message?
                ): Boolean {

                    val transport =
                        resultMsg?.obj as? WebView.WebViewTransport
                            ?: return false

                    val popup = WebView(this@MainActivity)

                    popup.settings.javaScriptEnabled = true
                    popup.settings.domStorageEnabled = true
                    popup.settings.javaScriptCanOpenWindowsAutomatically = true
                    popup.settings.allowFileAccess = false
                    popup.settings.allowContentAccess = false

                    popup.alpha = 0f

                    root.addView(
                        popup,
                        LinearLayout.LayoutParams(1, 1)
                    )

                    popup.webViewClient = object : WebViewClient() {

                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): Boolean {
                            val url = request?.url ?: return true

                            if (isAllowedOnionUrl(url)) {
                                webView.loadUrl(url.toString())
                            }

                            closePopup(popup)
                            return true
                        }

                        override fun onPageStarted(
                            view: WebView?,
                            url: String?,
                            favicon: android.graphics.Bitmap?
                        ) {
                            if (url.isNullOrBlank() || url == "about:blank") {
                                return
                            }

                            val uri = Uri.parse(url)

                            if (isAllowedOnionUrl(uri)) {
                                webView.loadUrl(url)
                            }

                            closePopup(popup)
                        }
                    }

                    transport.webView = popup
                    resultMsg.sendToTarget()

                    return true
                }
            }

            visibility = View.GONE
        }

        root.addView(
            webView,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        // SPLASH SCREEN
        splash = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(40), dp(40), dp(40), dp(40))
            setBackgroundColor(Color.WHITE)
        }

        val splashLogo = ImageView(this).apply {
            setImageResource(R.drawable.logo)
            adjustViewBounds = true
            scaleType = ImageView.ScaleType.FIT_CENTER
        }

        splash.addView(
            splashLogo,
            LinearLayout.LayoutParams(
                (resources.displayMetrics.widthPixels * 0.75f).toInt(),
                -2
            )
        )

        statusText = TextView(this).apply {
            text = "Preparing secure connection..."
            textSize = 14f
            setTextColor(Color.rgb(95, 99, 104))
            gravity = Gravity.CENTER
            setPadding(0, dp(30), 0, dp(20))
        }

        val splashProgress = ProgressBar(this).apply {
            isIndeterminate = true
        }

        splash.addView(statusText)
        splash.addView(splashProgress)

        root.addView(
            splash,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        // BOTTOM TOOLBAR
        val bottomBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.WHITE)
            elevation = dp(8).toFloat()
            setPadding(0, dp(7), 0, dp(7))
        }

        backButton = createToolbarButton("‹")
        forwardButton = createToolbarButton("›")
        homeButton = createToolbarButton("⌂")
        reloadButton = createToolbarButton("↻")

        backButton.setOnClickListener {
            if (webView.canGoBack()) {
                webView.goBack()
            }
        }

        forwardButton.setOnClickListener {
            if (webView.canGoForward()) {
                webView.goForward()
            }
        }

        homeButton.setOnClickListener {
            if (proxyConfigured) {
                webView.loadUrl(SITE_URL)
            }
        }

        reloadButton.setOnClickListener {
            if (proxyConfigured) {
                webView.reload()
            }
        }

        bottomBar.addView(backButton, toolbarButtonParams())
        bottomBar.addView(forwardButton, toolbarButtonParams())
        bottomBar.addView(homeButton, toolbarButtonParams())
        bottomBar.addView(reloadButton, toolbarButtonParams())

        root.addView(
            bottomBar,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(54)
            )
        )

        setContentView(root)
        updateNavigationButtons()
    }

    private fun updateAddress(url: String) {
        val uri = Uri.parse(url)
        addressText.text = uri.host ?: "Opening website..."
    }

    private fun createToolbarButton(symbol: String): TextView {
        return TextView(this).apply {
            text = symbol
            textSize = 30f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(95, 99, 104))
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            isClickable = true
            isFocusable = true
        }
    }

    private fun toolbarButtonParams(): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(0, dp(44), 1f)
    }

    private fun updateNavigationButtons() {
        if (!::webView.isInitialized) return

        if (::backButton.isInitialized) {
            backButton.isEnabled = webView.canGoBack()
            backButton.alpha = if (backButton.isEnabled) 1f else 0.35f
        }

        if (::forwardButton.isInitialized) {
            forwardButton.isEnabled = webView.canGoForward()
            forwardButton.alpha = if (forwardButton.isEnabled) 1f else 0.35f
        }
    }

    private fun roundedBackground(color: Int, radius: Float): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = radius
        }
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    private fun closePopup(popup: WebView) {
        handler.post {
            try {
                popup.stopLoading()
                root.removeView(popup)
                popup.destroy()
            } catch (_: Exception) {
            }
        }
    }

    private fun showSplash(message: String) {
        if (!::splash.isInitialized) return

        statusText.text = message
        splash.visibility = View.VISIBLE
        webView.visibility = View.GONE
        progressBar.visibility = View.GONE
    }

    private fun checkTorStatus() {

        val service = torService

        if (service == null) {
            showSplash("Starting Tor service...")
            return
        }

        val port = service.socksPort

        val bootstrap = try {
            service.getInfo("status/bootstrap-phase")
        } catch (_: Exception) {
            null
        }

        val progress = Regex("""PROGRESS=(\d+)""")
            .find(bootstrap ?: "")
            ?.groupValues
            ?.getOrNull(1)
            ?.toIntOrNull()

        if (port <= 0 || progress != 100) {

            proxyConfigured = false
            configuringProxy = false
            pageLoaded = false

            val message = when {
                port <= 0 -> "Starting Tor service..."
                progress != null -> "Connecting to Tor... $progress%"
                else -> "Waiting for Tor connection..."
            }

            showSplash(message)
            return
        }

        if (!proxyConfigured && !configuringProxy) {
            configureProxy(port)
        }
    }

    private fun configureProxy(port: Int) {

        if (!WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) {
            showSplash("Please update Android System WebView.")
            return
        }

        try {

            configuringProxy = true

            val proxyConfig = ProxyConfig.Builder()
                .addProxyRule("socks5://127.0.0.1:$port")
                .build()

            statusText.text = "Tor connected. Opening Googlonion..."

            ProxyController.getInstance().setProxyOverride(
                proxyConfig,
                mainExecutor,
                Runnable {

                    if (isFinishing || isDestroyed) return@Runnable

                    configuringProxy = false
                    proxyConfigured = true
                    pageLoaded = false

                    showSplash("Opening Googlonion...")
                    webView.loadUrl(SITE_URL)
                }
            )

        } catch (_: Exception) {

            configuringProxy = false
            proxyConfigured = false

            showSplash("Unable to configure Tor connection.")
        }
    }

    @Deprecated("Deprecated in Android API")
    override fun onBackPressed() {

        if (::webView.isInitialized && webView.canGoBack()) {
            webView.goBack()
        } else {
            super.onBackPressed()
        }
    }

    override fun onDestroy() {

        handler.removeCallbacksAndMessages(null)

        if (torBound) {
            try {
                unbindService(torConnection)
            } catch (_: Exception) {
            }

            torBound = false
        }

        if (::webView.isInitialized) {
            webView.stopLoading()
            webView.destroy()
        }

        super.onDestroy()
    }
}
