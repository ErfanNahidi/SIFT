package ir.sift.app

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import android.webkit.WebView
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.webkit.JavaScriptReplyProxy
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val executor = Executors.newSingleThreadExecutor()
    private lateinit var container: FrameLayout
    private var webView: WebView? = null
    private var webViewManager: SiftWebViewManager? = null
    private var statusView: View? = null
    private var pendingPermission: Pair<String, JavaScriptReplyProxy>? = null
    private var releaseToCommit: String? = null
    private var platformBackCallback: OnBackInvokedCallback? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) window.setDecorFitsSystemWindows(true)
        window.statusBarColor = Color.rgb(16, 24, 32)
        window.navigationBarColor = Color.rgb(16, 24, 32)
        window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            platformBackCallback = OnBackInvokedCallback(::handleBackPressed)
            window.onBackInvokedDispatcher.registerOnBackInvokedCallback(
                OnBackInvokedDispatcher.PRIORITY_DEFAULT,
                platformBackCallback!!,
            )
        }
        container = FrameLayout(this)
        // Android 15 enforces edge-to-edge for targetSdk 35. Keep the WebView
        // content inside the visible area so the title and top controls remain readable.
        container.setOnApplyWindowInsetsListener { view, insets ->
            val safe = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            } else {
                @Suppress("DEPRECATION")
                android.graphics.Insets.of(
                    insets.systemWindowInsetLeft,
                    insets.systemWindowInsetTop,
                    insets.systemWindowInsetRight,
                    insets.systemWindowInsetBottom,
                )
            }
            view.setPadding(safe.left, safe.top, safe.right, safe.bottom)
            insets
        }
        setContentView(container)
        container.requestApplyInsets()
        showMessage(getString(R.string.shell_loading), retry = false)
        initializeWebRuntime(savedInstanceState)
    }

    override fun onNewIntent(intent: android.content.Intent?) {
        super.onNewIntent(intent)
        setIntent(intent)
        val uri = intent?.data ?: return
        if (SiftOriginPolicy.isTrustedWebOrigin(uri)) {
            webView?.let { webViewManager?.load(it, uri.toString()) }
        }
    }

    private fun initializeWebRuntime(savedInstanceState: Bundle?) {
        try {
            val bridge = bridge()
            val runtime = SiftWebRuntimeManager(this)
            val manager = SiftWebViewManager(this, bridge, ::showConnectionError, ::hideLoadingOverlay)
            webViewManager = manager
            val view = manager.create()
            webView = view
            container.addView(view)
            val restored = savedInstanceState?.let { view.restoreState(it) } != null
            if (restored) {
                statusView?.let(container::removeView)
                statusView = null
                return
            }
            executor.execute {
                val decision = runtime.inspect()
                runOnUiThread {
                    val target = when (decision) {
                        is WebRuntimeDecision.Compatible -> {
                            releaseToCommit = decision.release.releaseId
                            Uri.parse(SiftDeepLinkManager.initialUrl(intent, BuildConfig.SIFT_WEB_URL))
                                .buildUpon()
                                .appendQueryParameter("sift_release", decision.release.releaseId)
                                .build()
                                .toString()
                        }
                        is WebRuntimeDecision.UseCachedRelease -> cachedUrl(decision.releaseId)
                        is WebRuntimeDecision.Incompatible -> null
                        WebRuntimeDecision.NoCompatibleRelease -> if (BuildConfig.DEBUG) {
                            SiftDeepLinkManager.initialUrl(intent, BuildConfig.SIFT_WEB_URL)
                        } else null
                    }
                    if (target != null) {
                        manager.load(view, target)
                    } else {
                        val message = if (decision is WebRuntimeDecision.Incompatible) {
                            getString(R.string.shell_incompatible)
                        } else getString(R.string.shell_release_unavailable)
                        showMessage(message, retry = true)
                    }
                }
            }
        } catch (_: Exception) {
            showMessage(getString(R.string.shell_webview_unsupported), retry = false)
        }
    }

    private fun bridge() = SiftNativeBridge(
        context = this,
        connectivity = SiftConnectivityManager(this),
        notificationPermission = ::requestNotificationPermission,
        onFrontendReady = ::markFrontendReady,
    )

    private fun markFrontendReady(releaseId: String) {
        if (releaseToCommit == releaseId) {
            SiftWebRuntimeManager(this).markCompatibleLoaded(releaseId)
            releaseToCommit = null
        }
        hideLoadingOverlay()
    }

    private fun hideLoadingOverlay() {
        runOnUiThread {
            statusView?.let(container::removeView)
            statusView = null
        }
    }

    private fun requestNotificationPermission(id: String, replyProxy: JavaScriptReplyProxy) {
        if (Build.VERSION.SDK_INT < 33 || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
            reply(replyProxy, id, true)
            return
        }
        if (pendingPermission != null) {
            reply(replyProxy, id, false, "permission_request_in_progress")
            return
        }
        pendingPermission = id to replyProxy
        requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQUEST_NOTIFICATION_PERMISSION)
    }

    @Deprecated("Used for compatibility with the minSdk and permission dialog callback")
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != REQUEST_NOTIFICATION_PERMISSION) return
        val pending = pendingPermission ?: return
        pendingPermission = null
        reply(pending.second, pending.first, grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED)
    }

    private fun reply(replyProxy: JavaScriptReplyProxy, id: String, granted: Boolean, error: String? = null) {
        val response = org.json.JSONObject().put("id", id).put("ok", error == null)
        if (error == null) response.put("result", org.json.JSONObject().put("granted", granted))
        else response.put("error", error)
        runCatching { replyProxy.postMessage(response.toString()) }
    }

    private fun showConnectionError() {
        runOnUiThread { showMessage(getString(R.string.shell_connection_error), retry = true) }
    }

    private fun showMessage(message: String, retry: Boolean) {
        statusView?.let(container::removeView)
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(32, 32, 32, 32)
            setBackgroundColor(Color.rgb(16, 24, 32))
        }
        val title = TextView(this).apply {
            text = "SIFT"
            textSize = 28f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }
        val body = TextView(this).apply {
            text = message
            textSize = 16f
            setTextColor(Color.rgb(196, 207, 218))
            gravity = Gravity.CENTER
            setPadding(0, 20, 0, 20)
        }
        panel.addView(title)
        panel.addView(body)
        if (retry) panel.addView(Button(this).apply {
            text = getString(R.string.shell_retry)
            setOnClickListener { recreate() }
        })
        statusView = panel
        container.addView(panel, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
    }

    private fun cachedUrl(releaseId: String): String = Uri.parse(BuildConfig.SIFT_WEB_URL).buildUpon()
        .appendQueryParameter("sift_cached", releaseId)
        .build().toString()

    override fun onSaveInstanceState(outState: Bundle) {
        webView?.saveState(outState)
        super.onSaveInstanceState(outState)
    }

    @Deprecated("Use system back navigation")
    override fun onBackPressed() {
        handleBackPressed()
    }

    private fun handleBackPressed() {
        val view = webView
        if (view == null) return
        if (view.canGoBack()) {
            view.goBack()
        } else {
            view.evaluateJavascript("window.dispatchEvent(new Event('sift:back'))", null)
        }
    }

    override fun onDestroy() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            platformBackCallback?.let(window.onBackInvokedDispatcher::unregisterOnBackInvokedCallback)
            platformBackCallback = null
        }
        webView?.apply {
            stopLoading()
            removeAllViews()
            destroy()
        }
        webViewManager = null
        executor.shutdownNow()
        super.onDestroy()
    }

    companion object {
        private const val REQUEST_NOTIFICATION_PERMISSION = 7321
    }
}
