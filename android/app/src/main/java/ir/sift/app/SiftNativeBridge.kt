package ir.sift.app

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.webkit.WebView
import androidx.webkit.JavaScriptReplyProxy
import androidx.webkit.WebMessageCompat
import androidx.webkit.WebViewCompat
import org.json.JSONObject

class SiftNativeBridge(
    private val context: Context,
    private val connectivity: SiftConnectivityManager,
    private val notificationPermission: (String, JavaScriptReplyProxy) -> Unit,
    private val onFrontendReady: (String) -> Unit,
) {
    fun install(webView: WebView) {
        WebViewCompat.addWebMessageListener(
            webView,
            "SiftNative",
            setOf("https://web.siftapp.ir"),
        ) { _, message: WebMessageCompat, sourceOrigin, isMainFrame, replyProxy ->
            if (!isMainFrame || !SiftOriginPolicy.isTrustedWebOrigin(sourceOrigin)) return@addWebMessageListener
            handle(message.data ?: "", replyProxy)
        }
    }

    private fun handle(raw: String, replyProxy: JavaScriptReplyProxy) {
        if (raw.length > 8192) {
            reply(replyProxy, null, error = "message_too_large")
            return
        }
        val request = runCatching { JSONObject(raw) }.getOrNull()
        val id = request?.optString("id")?.takeIf { it.matches(Regex("[A-Za-z0-9_-]{1,80}")) }
        val method = request?.optString("method")
        if (request == null || id == null || method.isNullOrBlank()) {
            reply(replyProxy, id, error = "invalid_request")
            return
        }
        val params = request.optJSONObject("params") ?: JSONObject()
        when (method) {
            "getPlatformInfo" -> reply(replyProxy, id, JSONObject()
                .put("platform", "android")
                .put("appVersion", BuildConfig.VERSION_NAME)
                .put("shellVersion", BuildConfig.SIFT_SHELL_VERSION)
                .put("sdk", Build.VERSION.SDK_INT))
            "getAppVersion" -> reply(replyProxy, id, JSONObject().put("version", BuildConfig.VERSION_NAME))
            "getNetworkStatus" -> reply(replyProxy, id, JSONObject().put("online", connectivity.isOnline()))
            "getNotificationPermissionStatus" -> reply(replyProxy, id, JSONObject().put("granted", notificationPermissionGranted()))
            "requestNotificationPermission" -> notificationPermission(id, replyProxy)
            "openExternalUrl" -> openExternalUrl(id, params, replyProxy)
            "requestSecureStorageOperation" -> secureStorage(id, params, replyProxy)
            "frontendReady" -> {
                val releaseId = params.optString("release_id")
                if (releaseId.matches(Regex("[A-Za-z0-9._+-]{1,120}"))) {
                    onFrontendReady(releaseId)
                    reply(replyProxy, id, JSONObject().put("accepted", true))
                } else reply(replyProxy, id, error = "invalid_release_id")
            }
            "registerDevice", "updatePushToken" -> reply(replyProxy, id, error = "push_registration_unavailable")
            else -> reply(replyProxy, id, error = "unsupported_operation")
        }
    }

    private fun openExternalUrl(id: String, params: JSONObject, replyProxy: JavaScriptReplyProxy) {
        val uri = runCatching { Uri.parse(params.optString("url")) }.getOrNull()
        if (uri == null || !SiftOriginPolicy.isSafeExternalUrl(uri)) {
            reply(replyProxy, id, error = "invalid_external_url")
            return
        }
        val intent = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (intent.resolveActivity(context.packageManager) == null) {
            reply(replyProxy, id, error = "no_external_handler")
        } else {
            context.startActivity(intent)
            reply(replyProxy, id, JSONObject().put("opened", true))
        }
    }

    private fun secureStorage(id: String, params: JSONObject, replyProxy: JavaScriptReplyProxy) {
        val operation = params.optString("operation")
        val key = params.optString("key")
        val result = runCatching {
            when (operation) {
                "get" -> JSONObject().put("value", SiftSecureStorage.get(context, key))
                "set" -> {
                    SiftSecureStorage.set(context, key, params.optString("value"))
                    JSONObject().put("stored", true)
                }
                "remove" -> {
                    SiftSecureStorage.remove(context, key)
                    JSONObject().put("removed", true)
                }
                else -> error("unsupported_storage_operation")
            }
        }
        result.fold(
            onSuccess = { reply(replyProxy, id, it) },
            onFailure = { reply(replyProxy, id, error = "secure_storage_request_rejected") },
        )
    }

    private fun notificationPermissionGranted(): Boolean =
        Build.VERSION.SDK_INT < 33 || context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun reply(replyProxy: JavaScriptReplyProxy, id: String?, result: JSONObject? = null, error: String? = null) {
        val response = JSONObject().put("id", id)
        if (error == null) response.put("ok", true).put("result", result ?: JSONObject())
        else response.put("ok", false).put("error", error)
        runCatching { replyProxy.postMessage(response.toString()) }
    }
}
