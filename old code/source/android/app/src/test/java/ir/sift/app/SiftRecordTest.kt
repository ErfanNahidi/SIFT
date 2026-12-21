package ir.sift.app

import ir.sift.app.data.SiftRecord
import org.junit.Assert.assertTrue
import org.junit.Test

class SiftRecordTest {
    @Test
    fun syntheticFixtureIsExplicitlyMarked() {
        val record = SiftRecord(
            id = "SIFT-TEST-001",
            title = "Synthetic parser validation fixture",
            description = "Test record",
            severity = "unknown",
            sourceId = "synthetic-fixture",
            publishedAt = "2026-01-01T00:00:00Z",
            updatedAt = "2026-01-01T00:00:00Z",
            isSynthetic = true
        )

        assertTrue(record.isSynthetic)
    }
}
