package ir.sift.app.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import ir.sift.app.notifications.SiftNotifications

class SiftSyncWorker(
    appContext: Context,
    workerParameters: WorkerParameters
) : CoroutineWorker(appContext, workerParameters) {
    override suspend fun doWork(): Result = try {
        val result = SiftSyncEngine.sync(applicationContext)
        SiftNotifications.showNewRecords(applicationContext, result.addedRecords)
        Result.success()
    } catch (_: Exception) {
        Result.retry()
    }

    companion object {
        const val UNIQUE_PERIODIC_WORK = "sift-periodic-sync"
    }
}
