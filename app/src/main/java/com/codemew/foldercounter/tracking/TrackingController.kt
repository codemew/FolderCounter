package com.codemew.foldercounter.tracking

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.ContextCompat
import com.codemew.foldercounter.data.Prefs

object TrackingController {
    private const val TAG = "FoldTracking"

    /**
     * Starts tracking, or switches the running service to the current notification setting.
     *
     * With notifications on, the service runs in the foreground with its notification, which keeps it alive.
     * With them off, it runs as a plain background service and shows nothing; Android then only keeps it
     * running if the app's battery use is Unrestricted.
     */
    fun start(context: Context) {
        val foreground = Prefs(context).notificationsEnabled
        val intent = Intent(context, FoldTrackingService::class.java)
            .putExtra(FoldTrackingService.EXTRA_FOREGROUND, foreground)
        try {
            if (foreground) ContextCompat.startForegroundService(context, intent) else context.startService(intent)
        } catch (e: IllegalStateException) {
            // The app is in the background (e.g. a widget update) and may not start services now.
            // Tracking resumes the next time the app is opened or the phone restarts.
            Log.w(TAG, "Could not start tracking from the background", e)
        } catch (e: SecurityException) {
            Log.w(TAG, "Could not start tracking", e)
        }
    }

    fun stop(context: Context) {
        context.stopService(Intent(context, FoldTrackingService::class.java))
    }

    /** Applies a changed notification setting to the running service. Call from the foreground. */
    fun applyNotificationSetting(context: Context) {
        if (Prefs(context).trackingEnabled) start(context)
    }

    fun ensureRunning(context: Context) {
        if (Prefs(context).trackingEnabled && !LiveState.state.value.running) start(context)
    }
}
