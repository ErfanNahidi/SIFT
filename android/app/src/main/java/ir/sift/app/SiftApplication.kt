package ir.sift.app

import android.app.Application
import ir.sift.app.data.SiftDatabase
import ir.sift.app.data.SiftRecord
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SiftApplication : Application() {
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        applicationScope.launch {
            val dao = SiftDatabase.get(this@SiftApplication).siftDao()
            if (dao.count() == 0) {
                dao.upsertAll(
                    listOf(
                        SiftRecord(
                            id = "SIFT-TEST-001",
                            title = "Synthetic parser validation fixture",
                            description = "A clearly marked synthetic record used to validate the offline Android experience.",
                            severity = "unknown",
                            sourceId = "synthetic-ui-fixture",
                            publishedAt = "2026-01-01T00:00:00Z",
                            updatedAt = "2026-01-01T00:00:00Z",
                            isSynthetic = true
                        ),
                        SiftRecord(
                            id = "SIFT-TEST-002",
                            title = "Synthetic severity filter example",
                            description = "A non-production example used to exercise severity filtering and detail navigation.",
                            severity = "high",
                            sourceId = "synthetic-ui-fixture",
                            publishedAt = "2026-01-02T00:00:00Z",
                            updatedAt = "2026-01-03T00:00:00Z",
                            isSynthetic = true
                        ),
                        SiftRecord(
                            id = "SIFT-TEST-003",
                            title = "Synthetic update and watchlist example",
                            description = "A non-production example used to exercise update and watchlist screens.",
                            severity = "medium",
                            sourceId = "synthetic-ui-fixture",
                            publishedAt = "2026-01-04T00:00:00Z",
                            updatedAt = "2026-01-05T00:00:00Z",
                            isSynthetic = true
                        )
                    )
                )
            }
        }
    }
}
