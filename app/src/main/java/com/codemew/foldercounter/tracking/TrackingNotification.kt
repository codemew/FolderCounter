package com.codemew.foldercounter.tracking

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.codemew.foldercounter.R
import com.codemew.foldercounter.data.Prefs
import com.codemew.foldercounter.data.Totals
import com.codemew.foldercounter.ui.MainActivity

object TrackingNotification {
    const val ID = 1
    private const val CHANNEL_ID = "tracking"

    /** Minimum importance: no sound, no status bar icon, tucked at the bottom of the shade. */
    fun createChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.channel_tracking),
            NotificationManager.IMPORTANCE_MIN,
        ).apply {
            description = context.getString(R.string.channel_tracking_desc)
            setShowBadge(false)
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun build(context: Context, today: Totals?): Notification {
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.notif_title))
            .apply {
                if (today != null) setContentText(todayText(context, today))
            }
            .setContentIntent(open)
            .setOngoing(true)
            .setSilent(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    private fun todayText(context: Context, today: Totals): String {
        val res = context.resources
        return context.getString(
            R.string.notif_text,
            res.getQuantityString(R.plurals.count_folds, today.folds, today.folds),
            res.getQuantityString(R.plurals.count_unfolds, today.unfolds, today.unfolds),
        )
    }

    /**
     * Updates the shown notification with today's counts. Does nothing while notifications are off in the
     * app: the service then runs without one, and posting here would bring it back.
     */
    fun notify(context: Context, notification: Notification) {
        if (!Prefs(context).notificationsEnabled) return
        // Android 12 has no runtime notification permission; from Android 13 it must be granted.
        val allowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (allowed) context.getSystemService(NotificationManager::class.java).notify(ID, notification)
    }
}
