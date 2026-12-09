package com.googlonion.monitor

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import org.torproject.jni.TorService
import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature
import java.util.concurrent.Executor

class MainActivity : Activity() {

    companion object {
        private const val DASHBOARD_URL =
            "http://goognwxv24yzkmhrztxjxoeukambxdak7dhs2cqst7rcs3j6fpss6zad.onion/dashboard.php"
        private const val GOLD = 0xFFD4AF37.toInt()
        private const val BACKGROUND = 0xFF090909.toInt()
    }

    private lateinit var webView: WebView
    private lateinit var statusView: TextView
    private lateinit var progressBar: ProgressBar

    private var torService: TorService? = null
    private var torBound = false
    private var proxyConfigured = false
    private val handler = Handler(Looper.getMainLooper())
    private val mainExecutor = Executor { command -> runOnUiThread(command) }

    private val checkTor = object : Runnable {
        override fun run() {
            val service = torService
            if (service == null) {
                statusView.text = "Iniciando Tor…"
                handler.postDelayed(this, 1000)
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
                ?.groupValues?.getOrNull(1)?.toIntOrNull()

            when {
                port <= 0 -> statusView.text = "Iniciando conexão Tor…"
                progress != null && progress < 100 ->
                    statusView.text = "Conectando ao Tor… $progress%"
                progress == 100 -> {
                    if (!proxyConfigured) configureProxy(port)
                }
                else -> statusView.text = "Aguardando conexão Tor…"
            }

            if (!proxyConfigured) handler.postDelayed(this, 1500)
        }
    }

    private val torConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            val localBinder = binder as? TorService.LocalBinder
            torService = localBinder?.service
            statusView.text = "Serviço Tor conectado. Preparando navegador…"
            handler.removeCallbacks(checkTor)
            handler.post(checkTor)
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            torService = null
            proxyConfigured = false
            statusView.text = "Conexão Tor interrompida."
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = BACKGROUND
        window.navigationBarColor = BACKGROUND
        createBrowserUi()

        val torIntent = Intent(this, TorService::class.java)
        torBound = bindService(torIntent, torConnection, Context.BIND_AUTO_CREATE)
        if (!torBound) {
            statusView.text = "Não foi possível iniciar o serviço Tor."
        }
    }

    private fun createBrowserUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(BACKGROUND)
        }

        val toolbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(12, 8, 12, 8)
            setBackgroundColor(0xFF111111.toInt())
        }

        val title = TextView(this).apply {
            text = "GOOGLONION BROWSER"
            textSize = 16f
            setTextColor(GOLD)
            setTypeface(null, android.graphics.Typeface.BOLD)
            gravity = Gravity.CENTER_VERTICAL
        }
        toolbar.addView(title, LinearLayout.LayoutParams(0, 48, 1f))

        val backButton = Button(this).apply {
            text = "‹"
            textSize = 22f
            setTextColor(GOLD)
            setBackgroundColor(Color.TRANSPARENT)
            setOnClickListener { if (webView.canGoBack()) webView.goBack() }
        }
        toolbar.addView(backButton, LinearLayout.LayoutParams(48, 48))

        val reloadButton = Button(this).apply {
            text = "↻"
            textSize = 22f
            setTextColor(GOLD)
            setBackgroundColor(Color.TRANSPARENT)
            setOnClickListener {
                if (proxyConfigured) webView.reload() else statusView.text = "Aguardando conexão Tor…"
            }
        }
        toolbar.addView(reloadButton, LinearLayout.LayoutParams(48, 48))

        statusView = TextView(this).apply {
            text = "Preparando conexão Tor…"
            textSize = 12f
            setTextColor(0xFFE0E0E0.toInt())
            setPadding(14, 7, 14, 7)
            setBackgroundColor(0xFF1B1B1B.toInt())
        }

        progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            isIndeterminate = true
            visibility = View.VISIBLE
        }

        webView = WebView(this).apply {
            setBackgroundColor(Color.WHITE)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.databaseEnabled = true
            settings.loadsImagesAutomatically = true
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            settings.javaScriptCanOpenWindowsAutomatically = false
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = false

                override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                    progressBar.visibility = View.VISIBLE
                    statusView.text = "Carregando painel…"
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    progressBar.visibility = View.GONE
                    statusView.text = "Painel conectado"
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    if (newProgress >= 100) progressBar.visibility = View.GONE
                    else progressBar.visibility = View.VISIBLE
                }
            }
        }

        root.addView(toolbar)
        root.addView(statusView)
        root.addView(progressBar, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 3
        ))
        root.addView(webView, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        ))
        setContentView(root)
    }

    private fun configureProxy(port: Int) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) {
            statusView.text = "Este Android System WebView não oferece suporte ao proxy necessário. Atualize o Android System WebView."
            progressBar.visibility = View.GONE
            return
        }

        try {
            val proxyConfig = ProxyConfig.Builder()
                .addProxyRule("socks5://127.0.0.1:$port")
                .build()

            statusView.text = "Tor conectado. Abrindo seu painel…"
            ProxyController.getInstance().setProxyOverride(
                proxyConfig,
                mainExecutor,
                Runnable {
                    if (!isFinishing && !isDestroyed) {
                        proxyConfigured = true
                        webView.loadUrl(DASHBOARD_URL)
                    }
                }
            )
        } catch (error: Exception) {
            statusView.text = "Erro ao configurar o acesso Tor: ${error.localizedMessage ?: "verifique o WebView"}"
            progressBar.visibility = View.GONE
        }
    }

    override fun onBackPressed() {
        if (::webView.isInitialized && webView.canGoBack()) webView.goBack()
        else super.onBackPressed()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        if (torBound) {
            try { unbindService(torConnection) } catch (_: Exception) { }
            torBound = false
        }
        if (::webView.isInitialized) {
            webView.stopLoading()
            webView.destroy()
        }
        super.onDestroy()
    }
}
