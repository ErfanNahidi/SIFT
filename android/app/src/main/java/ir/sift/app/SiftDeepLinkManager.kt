package ir.sift.app

import android.content.Intent
import android.net.Uri

object SiftDeepLinkManager {
    fun initialUrl(intent: Intent?, defaultUrl: String): String {
        val uri = intent?.data ?: return defaultUrl
        if (!SiftOriginPolicy.isTrustedWebOrigin(uri)) return defaultUrl
        val recordId = uri.getQueryParameter("cve")
            ?: uri.lastPathSegment?.takeIf { it.startsWith("CVE-", ignoreCase = true) }
        if (recordId != null && recordId.matches(Regex("(?i)CVE-[0-9]{4}-[0-9]+"))) {
            return Uri.parse(defaultUrl).buildUpon().appendQueryParameter("cve", recordId.uppercase()).build().toString()
        }
        return uri.toString()
    }
}
