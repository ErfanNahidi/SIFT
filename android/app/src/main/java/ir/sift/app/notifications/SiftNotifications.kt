package ir.sift.app.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import ir.sift.app.MainActivity
import ir.sift.app.R
import ir.sift.app.data.SiftRecord

object SiftNotifications {
    private const val CRITICAL_CHANNEL_ID = "sift_critical_alerts"
    private const val HIGH_CHANNEL_ID = "sift_high_alerts"
    private const val CRITICAL_NOTIFICATION_ID = 4101
    private const val HIGH_NOTIFICATION_ID = 4102

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CRITICAL_CHANNEL_ID,
                context.getString(R.string.notification_critical_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notification_critical_channel_description)
                setSound(
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
            }
        )
        manager.createNotificationChannel(
            NotificationChannel(
                HIGH_CHANNEL_ID,
                context.getString(R.string.notification_high_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = context.getString(R.string.notification_high_channel_description)
                setSound(null, null)
                enableVibration(false)
            }
        )
    }

    fun showNewRecords(context: Context, records: List<SiftRecord>) {
        if (records.isEmpty() || !NotificationManagerCompat.from(context).areNotificationsEnabled()) return
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) return

        val preferences = context.getSharedPreferences("sift_preferences", Context.MODE_PRIVATE)
        val policy = NotificationPolicy(
            keywords = preferences.getString("notification_keywords", "")
                .orEmpty()
                .split(',', '\n', ';'),
            notifyCritical = preferences.getBoolean("notify_critical", false),
            notifyHigh = preferences.getBoolean("notify_high", false)
        )
        val matching = records.filter { it.matchesNotificationPolicy(policy) }
        if (matching.isEmpty()) return

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val manager = NotificationManagerCompat.from(context)
        matching.groupBy { it.severity.lowercase() }.forEach { (severity, groupedRecords) ->
            val critical = severity == "critical"
            val title = when {
                critical && groupedRecords.size == 1 -> context.getString(R.string.notification_one_critical)
                critical -> context.getString(R.string.notification_many_critical, groupedRecords.size)
                groupedRecords.size == 1 -> context.getString(R.string.notification_one_high)
                else -> context.getString(R.string.notification_many_high, groupedRecords.size)
            }
            val channelId = if (critical) CRITICAL_CHANNEL_ID else HIGH_CHANNEL_ID
            val notification = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.drawable.ic_sift)
                .setContentTitle(title)
                .setContentText(context.getString(R.string.notification_tap_to_open))
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .setNumber(groupedRecords.size)
                .build()
            manager.notify(
                if (critical) CRITICAL_NOTIFICATION_ID else HIGH_NOTIFICATION_ID,
                notification
            )
        }
    }
}
