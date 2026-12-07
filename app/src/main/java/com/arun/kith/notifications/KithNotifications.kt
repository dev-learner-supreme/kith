package com.arun.kith.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.arun.kith.MainActivity
import com.arun.kith.R

/**
 * Local snap notifications for the Spark plan.
 *
 * Firebase Cloud Messaging delivers pushes through a server (Cloud Functions on
 * Blaze), so Kith cannot use server push while the project stays on Spark.
 * Instead the app reacts to its Firestore snapshot listener while the process is
 * alive and a WorkManager job checks every 15 minutes in the background.
 */
object KithNotifications {
    const val CHANNEL_ID = "kith_snaps"
    const val EXTRA_OPEN_INBOX = "com.arun.kith.extra.OPEN_INBOX"
    private const val NOTIFICATION_ID = 4201
    private const val CHANNEL_NAME = "New snaps"
    private const val CHANNEL_DESCRIPTION = "Tells you when a friend sends a snap."

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = CHANNEL_DESCRIPTION
            setShowBadge(true)
        }
        manager.createNotificationChannel(channel)
    }

    fun canPost(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    /**
     * Posts one summary notification and returns true when it was handed to the
     * system. A false result means the caller must not advance its last-seen
     * marker, so a missed snap is retried after the user grants permission.
     */
    fun postNewSnaps(
        context: Context,
        count: Int,
        latestSenderName: String,
        nowMinutes: Int? = null
    ): Boolean {
        if (count <= 0 || !canPost(context)) return false
        val prefs = NotificationPreferences(context)
        val quiet = if (nowMinutes == null) {
            prefs.isQuietNow()
        } else {
            prefs.quietHoursEnabled() &&
                QuietHours.isQuiet(nowMinutes, prefs.quietStartMinutes(), prefs.quietEndMinutes())
        }
        if (quiet) return false
        ensureChannel(context)

        val title = if (count == 1) "New snap from $latestSenderName" else "$count new snaps"
        val text = if (count == 1) {
            "Tap to open your inbox."
        } else {
            "Latest from $latestSenderName. Tap to open your inbox."
        }
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_INBOX, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_kith_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setGroup(CHANNEL_ID)
            .setOnlyAlertOnce(count > 1)
            .setCategory(NotificationCompat.CATEGORY_SOCIAL)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        return runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
            true
        }.getOrDefault(false)
    }

    fun cancel(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }
}
