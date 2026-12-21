package ir.sift.app

import android.net.Uri
import java.net.URI

object SiftOriginPolicy {
    fun isTrustedWebOrigin(uri: Uri): Boolean = isTrustedWebOrigin(uri.toString())

    fun isTrustedWebOrigin(value: String): Boolean = runCatching {
        val uri = URI(value)
        uri.scheme.equals("https", ignoreCase = true) &&
            uri.host.equals("web.siftapp.ir", ignoreCase = true) &&
            (uri.port == -1 || uri.port == 443) && uri.rawUserInfo == null
    }.getOrDefault(false)

    fun isSafeExternalUrl(uri: Uri): Boolean = isSafeExternalUrl(uri.toString())

    fun isSafeExternalUrl(value: String): Boolean = runCatching {
        val uri = URI(value)
        uri.scheme.equals("https", ignoreCase = true) &&
            !uri.host.isNullOrBlank() && uri.host.length <= 253 &&
            uri.rawUserInfo == null && (uri.port == -1 || uri.port in 1..65535)
    }.getOrDefault(false)
}
