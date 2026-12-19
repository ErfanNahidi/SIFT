package ir.sift.app.notifications

import ir.sift.app.data.SiftRecord
import java.util.Locale

data class NotificationPolicy(
    val keywords: List<String>,
    val notifyCritical: Boolean,
    val notifyHigh: Boolean
)

internal fun SiftRecord.matchesNotificationPolicy(policy: NotificationPolicy): Boolean {
    val severityEnabled = when (severity.lowercase(Locale.ROOT)) {
        "critical" -> policy.notifyCritical
        "high" -> policy.notifyHigh
        else -> false
    }
    if (!severityEnabled) return false

    val keywords = policy.keywords
        .map { it.trim() }
        .filter { it.isNotEmpty() }
    if (keywords.isEmpty()) return false

    val searchableText = "$title\n$description\n$affectedProducts".lowercase(Locale.ROOT)
    return keywords.any { it.lowercase(Locale.ROOT) in searchableText }
}
