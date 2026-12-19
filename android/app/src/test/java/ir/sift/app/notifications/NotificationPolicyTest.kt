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
                NotificationPolicy(listOf("android"), notifyCritical = true, notifyHigh = false)
            )
        )
        assertFalse(
            record.matchesNotificationPolicy(
                NotificationPolicy(listOf("apache"), notifyCritical = true, notifyHigh = false)
            )
        )
        assertFalse(
            record.matchesNotificationPolicy(
                NotificationPolicy(listOf("android"), notifyCritical = false, notifyHigh = true)
            )
        )
    }

    @Test
    fun doesNotNotifyForUnselectedSeverityOrEmptyKeywords() {
        assertFalse(
            record.copy(severity = "medium").matchesNotificationPolicy(
                NotificationPolicy(listOf("android"), notifyCritical = true, notifyHigh = true)
            )
        )
        assertFalse(
            record.matchesNotificationPolicy(
                NotificationPolicy(listOf(" ", ""), notifyCritical = true, notifyHigh = true)
            )
        )
    }
}
