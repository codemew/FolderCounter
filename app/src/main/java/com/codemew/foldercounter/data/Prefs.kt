package com.codemew.foldercounter.data

import android.content.Context
import androidx.core.content.edit
import com.codemew.foldercounter.appearance.ColorTheme
import com.codemew.foldercounter.appearance.GlassLevels

class Prefs(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("fold_counter", Context.MODE_PRIVATE)

    /** Whether the background tracking service should run (also restarts it after reboot). */
    var trackingEnabled: Boolean
        get() = sp.getBoolean(KEY_TRACKING, true)
        set(value) = sp.edit { putBoolean(KEY_TRACKING, value) }

    /**
     * Whether the tracking notification is shown. When off, the service's notification goes to a channel
     * that is blocked from the start, so nothing appears in the shade.
     */
    var notificationsEnabled: Boolean
        get() = sp.getBoolean(KEY_NOTIFICATIONS, true)
        set(value) = sp.edit { putBoolean(KEY_NOTIFICATIONS, value) }

    /** Last fold state seen by the tracker, so a change while it wasn't running is still counted. */
    var lastFolded: Boolean?
        get() = when (sp.getInt(KEY_LAST_FOLDED, -1)) {
            1 -> true
            0 -> false
            else -> null
        }
        set(value) = sp.edit { putInt(KEY_LAST_FOLDED, if (value == null) -1 else if (value) 1 else 0) }

    var appTheme: ColorTheme
        get() = ColorTheme.fromKey(sp.getString(KEY_APP_THEME, null)) ?: ColorTheme.Default
        set(value) = sp.edit { putString(KEY_APP_THEME, value.key) }

    /** The widget's colour theme, or null to use the app's. */
    var widgetTheme: ColorTheme?
        get() = ColorTheme.fromKey(sp.getString(KEY_WIDGET_THEME, null))
        set(value) = sp.edit { if (value == null) remove(KEY_WIDGET_THEME) else putString(KEY_WIDGET_THEME, value.key) }

    /** App glass transparency, 0 (frosted) to 1 (clear). */
    var appTransparency: Float
        get() = sp.getFloat(KEY_APP_TRANSPARENCY, GlassLevels.DEFAULT_TRANSPARENCY)
        set(value) = sp.edit { putFloat(KEY_APP_TRANSPARENCY, value.coerceIn(0f, 1f)) }

    /** Blur strength behind the app window, 0 to 1. */
    var frost: Float
        get() = sp.getFloat(KEY_FROST, GlassLevels.DEFAULT_FROST)
        set(value) = sp.edit { putFloat(KEY_FROST, value.coerceIn(0f, 1f)) }

    /** Widget background opacity, 0 (fully transparent) to 1. The app shows it as transparency (1 - opacity). */
    var widgetOpacity: Float
        get() = sp.getFloat(KEY_WIDGET_OPACITY, GlassLevels.DEFAULT_WIDGET_OPACITY)
        set(value) = sp.edit { putFloat(KEY_WIDGET_OPACITY, value.coerceIn(0f, 1f)) }

    var notificationPermissionAsked: Boolean
        get() = sp.getBoolean(KEY_NOTIF_ASKED, false)
        set(value) = sp.edit { putBoolean(KEY_NOTIF_ASKED, value) }

    private companion object {
        const val KEY_TRACKING = "tracking_enabled"
        const val KEY_NOTIFICATIONS = "notifications_enabled"
        const val KEY_LAST_FOLDED = "last_folded"
        const val KEY_APP_THEME = "app_theme"
        const val KEY_WIDGET_THEME = "widget_theme"
        const val KEY_APP_TRANSPARENCY = "app_transparency"
        const val KEY_FROST = "frost"
        const val KEY_WIDGET_OPACITY = "widget_opacity"
        const val KEY_NOTIF_ASKED = "notif_asked"
    }
}
