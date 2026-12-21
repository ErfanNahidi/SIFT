package ir.sift.app.notifications

import ir.sift.app.data.SiftRecord
import java.util.Locale

data class NotificationPolicy(
    val keywords: List<String>
)

internal fun SiftRecord.matchesNotificationPolicy(policy: NotificationPolicy): Boolean {
    if (severity.lowercase(Locale.ROOT) !in setOf("critical", "high")) return false

    val keywords = policy.keywords
        .map { it.trim() }
        .filter { it.isNotEmpty() }
    if (keywords.isEmpty()) return false

    val searchableText = "$title\n$description\n$affectedProducts".lowercase(Locale.ROOT)
    return keywords.any { it.lowercase(Locale.ROOT) in searchableText }
}
