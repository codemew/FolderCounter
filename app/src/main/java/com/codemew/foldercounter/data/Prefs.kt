package com.codemew.foldercounter.data

import android.content.Context
import androidx.core.content.edit

class Prefs(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("fold_counter", Context.MODE_PRIVATE)

    /** Whether the background tracking service should run (also restarts it after reboot). */
    var trackingEnabled: Boolean
        get() = sp.getBoolean(KEY_TRACKING, true)
        set(value) = sp.edit { putBoolean(KEY_TRACKING, value) }

    /** Last fold state seen by the tracker, so a change while it wasn't running is still counted. */
    var lastFolded: Boolean?
        get() = when (sp.getInt(KEY_LAST_FOLDED, -1)) {
            1 -> true
            0 -> false
            else -> null
        }
        set(value) = sp.edit { putInt(KEY_LAST_FOLDED, if (value == null) -1 else if (value) 1 else 0) }

    /** Widget background opacity, 0 (fully transparent) to 1. */
    var widgetOpacity: Float
        get() = sp.getFloat(KEY_WIDGET_OPACITY, 0.7f)
        set(value) = sp.edit { putFloat(KEY_WIDGET_OPACITY, value.coerceIn(0f, 1f)) }

    var notificationPermissionAsked: Boolean
        get() = sp.getBoolean(KEY_NOTIF_ASKED, false)
        set(value) = sp.edit { putBoolean(KEY_NOTIF_ASKED, value) }

    private companion object {
        const val KEY_TRACKING = "tracking_enabled"
        const val KEY_LAST_FOLDED = "last_folded"
        const val KEY_WIDGET_OPACITY = "widget_opacity"
        const val KEY_NOTIF_ASKED = "notif_asked"
    }
}
