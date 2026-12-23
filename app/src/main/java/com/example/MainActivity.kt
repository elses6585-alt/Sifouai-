package com.example

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.speech.RecognizerIntent
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.JsResult
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import org.json.JSONObject

private const val ASSET_URL = "file:///android_asset/sifo-ai.html"
private const val DARK_BG_HEX = "#0C0814"
private const val LIGHT_BG_HEX = "#F8F5FF"

class MainActivity : ComponentActivity() {

    private var webView: WebView? = null
    private var filePathCallback: ValueCallback<Array<Uri>>? = null
    private var isDarkTheme by mutableStateOf(true)

    private val photoPickerLauncher = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val callback = filePathCallback
        filePathCallback = null
        if (callback != null) {
            callback.onReceiveValue(if (uri != null) arrayOf(uri) else null)
        }
    }

    private val voiceLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val transcript = matches?.firstOrNull().orEmpty()
            val escaped = JSONObject.quote(transcript)
            webView?.post {
                webView?.evaluateJavascript("window.__onVoiceResult && window.__onVoiceResult($escaped);", null)
            }
        } else {
            webView?.post {
                webView?.evaluateJavascript("window.__onVoiceError && window.__onVoiceError('');", null)
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.parseColor(DARK_BG_HEX)),
            navigationBarStyle = SystemBarStyle.dark(Color.parseColor(DARK_BG_HEX)),
        )

        val sifoApp = application as SifoApplication
        val lastCrash = sifoApp.consumeLastCrashSummary()

        setContent {
            var crashDialogText by remember { mutableStateOf(lastCrash) }
            val containerBg = if (isDarkTheme) ComposeColor(0xFF0C0814) else ComposeColor(0xFFF8F5FF)

            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = ComposeColor(0xFFA855F7),
                    background = ComposeColor(0xFF0C0814),
                    surface = ComposeColor(0xFF151022),
                )
            ) {
                BackHandler {
                    val currentWebView = webView
                    if (currentWebView == null) {
                        finish()
                    } else {
                        currentWebView.evaluateJavascript("window.__onAndroidBack ? window.__onAndroidBack() : false") { result ->
                            if (result != "true") {
                                if (currentWebView.canGoBack()) {
                                    currentWebView.goBack()
                                } else {
                                    finish()
                                }
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(containerBg)
                        .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.ime))
                ) {
                    AndroidView(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("sifo_webview"),
                        factory = { ctx ->
                            WebView(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                )
                                setBackgroundColor(Color.parseColor(DARK_BG_HEX))
                                overScrollMode = WebView.OVER_SCROLL_NEVER

                                settings.apply {
                                    javaScriptEnabled = true
                                    domStorageEnabled = true
                                    databaseEnabled = false
                                    allowFileAccess = false
                                    allowContentAccess = false
                                    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                    mediaPlaybackRequiresUserGesture = true
                                    setSupportZoom(false)
                                    builtInZoomControls = false
                                    displayZoomControls = false
                                    loadWithOverviewMode = true
                                    useWideViewPort = true
                                    cacheMode = WebSettings.LOAD_DEFAULT
                                }

                                addJavascriptInterface(SifoAndroidBridge(this@MainActivity), "SifoAndroid")

                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?
                                    ): Boolean {
                                        val uri = request?.url ?: return false
                                        val url = uri.toString()
                                        if (url.startsWith("file:///android_asset/")) {
                                            return false
                                        }
                                        val scheme = uri.scheme?.lowercase().orEmpty()
                                        if (scheme == "https" || scheme == "http" || scheme == "mailto") {
                                            openExternalUri(uri)
                                            return true
                                        }
                                        return true
                                    }
                                }

                                webChromeClient = object : WebChromeClient() {
                                    override fun onShowFileChooser(
                                        view: WebView?,
                                        callback: ValueCallback<Array<Uri>>?,
                                        fileChooserParams: FileChooserParams?
                                    ): Boolean {
                                        filePathCallback?.onReceiveValue(null)
                                        filePathCallback = callback
                                        return try {
                                            photoPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                            true
                                        } catch (_: Throwable) {
                                            filePathCallback?.onReceiveValue(null)
                                            filePathCallback = null
                                            false
                                        }
                                    }

                                    override fun onJsConfirm(
                                        view: WebView?,
                                        url: String?,
                                        message: String?,
                                        result: JsResult?
                                    ): Boolean {
                                        if (isFinishing || isDestroyed) {
                                            result?.cancel()
                                            return true
                                        }
                                        android.app.AlertDialog.Builder(this@MainActivity)
                                            .setMessage(message.orEmpty())
                                            .setPositiveButton(android.R.string.ok) { _, _ -> result?.confirm() }
                                            .setNegativeButton(android.R.string.cancel) { _, _ -> result?.cancel() }
                                            .setOnCancelListener { result?.cancel() }
                                            .show()
                                        return true
                                    }
                                }

                                loadUrl(ASSET_URL)
                                webView = this
                            }
                        }
                    )

                    crashDialogText?.let { summary ->
                        AlertDialog(
                            onDismissRequest = {
                                sifoApp.clearLastCrashSummary()
                                crashDialogText = null
                            },
                            shape = RoundedCornerShape(22.dp),
                            title = { Text("Previous crash report") },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "sifo AI closed unexpectedly on its last run:",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                    Text(
                                        text = summary,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = FontFamily.Monospace
                                        ),
                                        color = MaterialTheme.colorScheme.error,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 4.dp),
                                    )
                                }
                            },
                            dismissButton = {
                                TextButton(
                                    onClick = {
                                        sifoApp.clearLastCrashSummary()
                                        crashDialogText = null
                                    }
                                ) {
                                    Text("Dismiss")
                                }
                            },
                            confirmButton = {
                                Button(
                                    onClick = {
                                        copyToClipboard(summary)
                                        sifoApp.clearLastCrashSummary()
                                        crashDialogText = null
                                    }
                                ) {
                                    Text("Copy & Close")
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        filePathCallback?.onReceiveValue(null)
        filePathCallback = null
        webView?.let { wv ->
            wv.stopLoading()
            wv.removeJavascriptInterface("SifoAndroid")
            (wv.parent as? ViewGroup)?.removeView(wv)
            wv.destroy()
        }
        webView = null
        super.onDestroy()
    }

    private fun openExternalUri(uri: Uri) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, uri))
        } catch (_: ActivityNotFoundException) {
            // No browser available
        }
    }

    private fun copyToClipboard(text: String) {
        try {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            clipboard?.setPrimaryClip(ClipData.newPlainText("sifo AI", text))
        } catch (_: Throwable) {
            // Ignore clipboard errors
        }
    }

    private fun applySystemBarTheme(dark: Boolean) {
        runOnUiThread {
            isDarkTheme = dark
            val bg = Color.parseColor(if (dark) DARK_BG_HEX else LIGHT_BG_HEX)
            webView?.setBackgroundColor(bg)
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.isAppearanceLightStatusBars = !dark
            controller.isAppearanceLightNavigationBars = !dark
            enableEdgeToEdge(
                statusBarStyle = if (dark) SystemBarStyle.dark(bg) else SystemBarStyle.light(bg, bg),
                navigationBarStyle = if (dark) SystemBarStyle.dark(bg) else SystemBarStyle.light(bg, bg),
            )
        }
    }

    private fun launchVoiceRecognizer(langTag: String) {
        runOnUiThread {
            try {
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(
                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                    )
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, langTag.ifBlank { "en-US" })
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                }
                voiceLauncher.launch(intent)
            } catch (_: Throwable) {
                val msg = JSONObject.quote("Voice input is not available on this device.")
                webView?.post {
                    webView?.evaluateJavascript("window.__onVoiceError && window.__onVoiceError($msg);", null)
                }
            }
        }
    }

    private inner class SifoAndroidBridge(private val activity: MainActivity) {
        @JavascriptInterface
        fun copyText(text: String) {
            activity.copyToClipboard(text)
        }

        @JavascriptInterface
        fun setTheme(theme: String) {
            activity.applySystemBarTheme(theme != "light")
        }

        @JavascriptInterface
        fun startVoiceInput(langTag: String) {
            activity.launchVoiceRecognizer(langTag)
        }
    }
}
