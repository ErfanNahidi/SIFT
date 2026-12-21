package ir.sift.app

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.view.ViewGroup
import android.webkit.SafeBrowsingResponse
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature

class SiftWebViewManager(
    private val context: Context,
    private val bridge: SiftNativeBridge,
    private val onMainFrameError: () -> Unit,
    private val onMainFrameFinished: () -> Unit,
) {
    @SuppressLint("SetJavaScriptEnabled")
    fun create(): WebView {
        check(WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
            "This Android System WebView does not support secure native messaging."
        }
        WebView.setWebContentsDebuggingEnabled(BuildConfig.DEBUG)
        WebViewCompat.startSafeBrowsing(context) { }
        return WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = false
                allowFileAccess = false
                allowContentAccess = false
                allowFileAccessFromFileURLs = false
                allowUniversalAccessFromFileURLs = false
                javaScriptCanOpenWindowsAutomatically = false
                setSupportMultipleWindows(false)
                mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
            }
            overScrollMode = WebView.OVER_SCROLL_NEVER
            isVerticalScrollBarEnabled = false
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                    routeUrl(request.url)

                @Suppress("DEPRECATION")
                override fun shouldOverrideUrlLoading(view: WebView, url: String): Boolean =
                    routeUrl(Uri.parse(url))

                override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                    if (!SiftOriginPolicy.isTrustedWebOrigin(Uri.parse(url)) && !isCachedFallback(url)) {
                        view.stopLoading()
                        onMainFrameError()
                    }
                }

                override fun onPageFinished(view: WebView, url: String) {
                    if (SiftOriginPolicy.isTrustedWebOrigin(Uri.parse(url))) onMainFrameFinished()
                }

                override fun onReceivedError(
                    view: WebView,
                    request: WebResourceRequest,
                    error: android.webkit.WebResourceError,
                ) {
                    if (request.isForMainFrame) onMainFrameError()
                }

                override fun onSafeBrowsingHit(
                    view: WebView,
                    request: WebResourceRequest,
                    threatType: Int,
                    callback: SafeBrowsingResponse,
                ) {
                    callback.backToSafety(true)
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onCreateWindow(view: WebView, isDialog: Boolean, isUserGesture: Boolean, resultMsg: android.os.Message): Boolean = false
                override fun onPermissionRequest(request: android.webkit.PermissionRequest) = request.deny()
            }
            bridge.install(this)
        }
    }

    fun load(webView: WebView, url: String) {
        val uri = Uri.parse(url)
        if (SiftOriginPolicy.isTrustedWebOrigin(uri) &&
            (uri.getQueryParameter("sift_cached") == null || isCachedFallback(url))) {
            webView.loadUrl(url)
        } else {
            onMainFrameError()
        }
    }

    private fun routeUrl(uri: Uri): Boolean {
        if (SiftOriginPolicy.isTrustedWebOrigin(uri)) return false
        if (SiftOriginPolicy.isSafeExternalUrl(uri)) {
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
        return true
    }

    private fun isCachedFallback(value: String): Boolean = runCatching {
        val uri = Uri.parse(value)
        SiftOriginPolicy.isTrustedWebOrigin(uri) && uri.getQueryParameter("sift_cached")?.matches(Regex("[A-Za-z0-9._+-]{1,120}")) == true
    }.getOrDefault(false)
}
