package com.codemew.foldercounter.tracking

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.ContextCompat
import com.codemew.foldercounter.data.Prefs

object TrackingController {
    private const val TAG = "FoldTracking"

    fun start(context: Context) {
        try {
            ContextCompat.startForegroundService(context, Intent(context, FoldTrackingService::class.java))
        } catch (e: IllegalStateException) {
            // ForegroundServiceStartNotAllowedException: the app is in the background (e.g. a widget update).
            // Tracking resumes the next time the app is opened or the phone restarts.
            Log.w(TAG, "Could not start tracking from the background", e)
        } catch (e: SecurityException) {
            Log.w(TAG, "Could not start tracking", e)
        }
    }

    fun stop(context: Context) {
        context.stopService(Intent(context, FoldTrackingService::class.java))
    }

    fun ensureRunning(context: Context) {
        if (Prefs(context).trackingEnabled && !LiveState.state.value.running) start(context)
    }
}
