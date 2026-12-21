package ir.sift.app

import android.app.Application
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.BackoffPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import ir.sift.app.notifications.SiftNotifications
import ir.sift.app.sync.SiftSyncWorker
import java.util.concurrent.TimeUnit

class SiftApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        SiftNotifications.createChannel(this)
        scheduleBackgroundSync(this)
    }
}

fun scheduleBackgroundSync(
    context: android.content.Context,
    intervalMinutes: Long? = null,
    wifiOnly: Boolean? = null,
    replaceExisting: Boolean = false
) {
    val preferences = context.getSharedPreferences("sift_preferences", android.content.Context.MODE_PRIVATE)
    val interval = intervalMinutes ?: preferences.getLong("sync_interval_minutes", 720L)
    val unmetered = wifiOnly ?: preferences.getBoolean("sync_wifi_only", true)
    preferences.edit().putLong("sync_interval_minutes", interval).putBoolean("sync_wifi_only", unmetered).apply()
    val request = PeriodicWorkRequestBuilder<SiftSyncWorker>(interval, TimeUnit.MINUTES)
        .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.HOURS)
        .setConstraints(
            Constraints.Builder()
                .setRequiredNetworkType(if (unmetered) NetworkType.UNMETERED else NetworkType.CONNECTED)
                .setRequiresBatteryNotLow(true)
                .build()
        )
        .build()
    WorkManager.getInstance(context).enqueueUniquePeriodicWork(
        SiftSyncWorker.UNIQUE_PERIODIC_WORK,
        if (replaceExisting) ExistingPeriodicWorkPolicy.UPDATE else ExistingPeriodicWorkPolicy.KEEP,
        request
    )
}
