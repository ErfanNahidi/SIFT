package ir.sift.app.notifications

import ir.sift.app.data.SiftRecord
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationPolicyTest {
    private val record = SiftRecord(
        id = "CVE-2026-1234",
        title = "Android kernel vulnerability",
        description = "A security issue in the kernel",
        severity = "critical",
        sourceId = "nvd",
        affectedProducts = "Android\nLinux",
        publishedAt = "",
        updatedAt = "",
        isSynthetic = false
    )

    @Test
    fun notifiesOnlyForEnabledSeverityAndMatchingTechnology() {
        assertTrue(
            record.matchesNotificationPolicy(
                NotificationPolicy(listOf("android"))
            )
        )
        assertFalse(
            record.matchesNotificationPolicy(
                NotificationPolicy(listOf("apache"))
            )
        )
        assertTrue(record.copy(severity = "high").matchesNotificationPolicy(NotificationPolicy(listOf("android"))))
    }

    @Test
    fun doesNotNotifyForUnselectedSeverityOrEmptyKeywords() {
        assertFalse(
            record.copy(severity = "medium").matchesNotificationPolicy(
                NotificationPolicy(listOf("android"))
            )
        )
        assertFalse(
            record.matchesNotificationPolicy(
                NotificationPolicy(listOf(" ", ""))
            )
        )
    }
}
