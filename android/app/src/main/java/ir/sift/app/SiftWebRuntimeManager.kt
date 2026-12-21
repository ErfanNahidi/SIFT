package ir.sift.app

import android.content.Context
import android.net.Uri
import android.util.Log
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

data class WebRelease(
    val releaseId: String,
    val frontendVersion: String,
    val minimumShellVersion: String,
    val supportedApiVersion: String,
)

sealed interface WebRuntimeDecision {
    data class Compatible(val release: WebRelease) : WebRuntimeDecision
    data class UseCachedRelease(val releaseId: String) : WebRuntimeDecision
    data class Incompatible(val release: WebRelease, val reason: String) : WebRuntimeDecision
    data object NoCompatibleRelease : WebRuntimeDecision
}

class SiftWebRuntimeManager(context: Context) {
    private val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    fun inspect(): WebRuntimeDecision {
        val metadata = fetchReleaseMetadata()
        if (metadata == null) {
            val cached = preferences.getString(LAST_COMPATIBLE_RELEASE, null)
            return cached?.let(WebRuntimeDecision::UseCachedRelease) ?: WebRuntimeDecision.NoCompatibleRelease
        }
        val reason = when {
            !metadata.releaseId.matches(Regex("[A-Za-z0-9._+-]{1,120}")) -> "invalid_release_id"
            metadata.minimumShellVersion.isBlank() || metadata.supportedApiVersion != "v1" -> "unsupported_contract"
            !isVersionAtLeast(BuildConfig.SIFT_SHELL_VERSION, metadata.minimumShellVersion) -> "shell_update_required"
            else -> null
        }
        if (reason != null) {
            val cached = preferences.getString(LAST_COMPATIBLE_RELEASE, null)
            return if (cached == null) WebRuntimeDecision.Incompatible(metadata, reason)
            else WebRuntimeDecision.UseCachedRelease(cached)
        }
        return WebRuntimeDecision.Compatible(metadata)
    }

    fun markCompatibleLoaded(releaseId: String) {
        if (releaseId.matches(Regex("[A-Za-z0-9._+-]{1,120}"))) {
            preferences.edit().putString(LAST_COMPATIBLE_RELEASE, releaseId).apply()
        }
    }

    private fun fetchReleaseMetadata(): WebRelease? {
        val uri = Uri.parse(BuildConfig.SIFT_WEB_URL).buildUpon().appendPath("sift-release.json").build()
        if (!SiftOriginPolicy.isTrustedWebOrigin(uri)) return null

        repeat(MANIFEST_ATTEMPTS) { attempt ->
            val release = runCatching { requestReleaseMetadata(uri) }
                .onFailure { Log.w(TAG, "Could not read the SIFT web release manifest (attempt ${attempt + 1})", it) }
                .getOrNull()
            if (release != null) return release
            if (attempt < MANIFEST_ATTEMPTS - 1) {
                try {
                    Thread.sleep(MANIFEST_RETRY_DELAY_MS)
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                    return null
                }
            }
        }
        return null
    }

    private fun requestReleaseMetadata(uri: Uri): WebRelease {
        val connection = URL(uri.toString()).openConnection() as HttpURLConnection
        connection.connectTimeout = 12_000
        connection.readTimeout = 12_000
        connection.instanceFollowRedirects = false
        connection.useCaches = false
        connection.setRequestProperty("Accept", "application/json")
        connection.setRequestProperty("Accept-Encoding", "identity")
        connection.setRequestProperty("Cache-Control", "no-cache")
        connection.setRequestProperty("User-Agent", "SIFT-Android-Shell/${BuildConfig.VERSION_NAME}")
        try {
            check(connection.responseCode == HttpURLConnection.HTTP_OK) {
                "Manifest request returned HTTP ${connection.responseCode}"
            }
            val finalUri = Uri.parse(connection.url.toString())
            check(SiftOriginPolicy.isTrustedWebOrigin(finalUri))
            val contentLength = connection.contentLengthLong
            check(contentLength < MAX_MANIFEST_BYTES) { "SIFT release manifest is too large" }
            val text = connection.inputStream.use(::readBoundedManifest)
            val json = JSONObject(text)
            check(json.optString("release_status") == "active")
            return WebRelease(
                releaseId = json.optString("release_id"),
                frontendVersion = json.optString("frontend_version"),
                minimumShellVersion = json.optString("minimum_shell_version"),
                supportedApiVersion = json.optString("supported_api_version"),
            )
        } finally {
            connection.disconnect()
        }
    }

    private fun readBoundedManifest(input: InputStream): String {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(4096)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            check(output.size() + count <= MAX_MANIFEST_BYTES) { "SIFT release manifest is too large" }
            output.write(buffer, 0, count)
        }
        check(output.size() > 0) { "SIFT release manifest is empty" }
        return output.toByteArray().toString(Charsets.UTF_8)
    }

    private fun isVersionAtLeast(current: String, minimum: String): Boolean {
        fun parts(value: String): List<Int>? {
            val core = value.substringBefore('-').substringBefore('+')
            val values = core.split('.')
            if (values.isEmpty() || values.size > 4 || values.any { it.toIntOrNull() == null }) return null
            return values.map { it.toInt() }.let { it + List(4 - it.size) { 0 } }
        }
        val currentParts = parts(current) ?: return false
        val minimumParts = parts(minimum) ?: return false
        for (index in currentParts.indices) {
            if (currentParts[index] != minimumParts[index]) return currentParts[index] > minimumParts[index]
        }
        return true
    }

    companion object {
        private const val TAG = "SiftWebRuntime"
        private const val MANIFEST_ATTEMPTS = 2
        private const val MANIFEST_RETRY_DELAY_MS = 500L
        private const val MAX_MANIFEST_BYTES = 32_768L
        private const val PREFERENCES = "sift_web_runtime"
        private const val LAST_COMPATIBLE_RELEASE = "last_compatible_release"
    }
}
