package com.codemew.foldercounter.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.codemew.foldercounter.appearance.ColorTheme
import com.codemew.foldercounter.appearance.GlassLevels
import com.codemew.foldercounter.data.DashboardStats
import com.codemew.foldercounter.data.FoldRepository
import com.codemew.foldercounter.data.Prefs
import com.codemew.foldercounter.data.Totals
import com.codemew.foldercounter.tracking.LiveFoldState
import com.codemew.foldercounter.tracking.LiveState
import com.codemew.foldercounter.tracking.TrackingController
import com.codemew.foldercounter.widget.WidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId

data class SettingsState(
    val trackingEnabled: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val appTheme: ColorTheme = ColorTheme.Default,
    /** 0 (frosted) to 1 (clear glass). */
    val appTransparency: Float = GlassLevels.DEFAULT_TRANSPARENCY,
    /** Blur strength behind the window, 0 to 1. */
    val frost: Float = GlassLevels.DEFAULT_FROST,
    /** null: same as the app. */
    val widgetTheme: ColorTheme? = null,
    /** 0 (solid) to 1 (clear). Stored as the widget's opacity, 1 - this. */
    val widgetTransparency: Float = 1f - GlassLevels.DEFAULT_WIDGET_OPACITY,
) {
    val effectiveWidgetTheme: ColorTheme get() = widgetTheme ?: appTheme

    companion object {
        fun load(prefs: Prefs) = SettingsState(
            trackingEnabled = prefs.trackingEnabled,
            notificationsEnabled = prefs.notificationsEnabled,
            appTheme = prefs.appTheme,
            appTransparency = prefs.appTransparency,
            frost = prefs.frost,
            widgetTheme = prefs.widgetTheme,
            widgetTransparency = 1f - prefs.widgetOpacity,
        )
    }
}

class DashboardViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = FoldRepository.get(application)
    private val prefs = Prefs(application)

    val live: StateFlow<LiveFoldState> = LiveState.state

    /** Durations keep growing while the app is open, so stats are refreshed periodically as well as on writes. */
    private val ticker = flow {
        while (true) {
            emit(Unit)
            delay(REFRESH_MS)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val stats: StateFlow<DashboardStats?> = combine(repository.changes, ticker) { version, _ -> version }
        .mapLatest {
            withContext(Dispatchers.IO) {
                repository.loadDashboard(System.currentTimeMillis(), ZoneId.systemDefault())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _settings = MutableStateFlow(SettingsState.load(prefs))
    val settings: StateFlow<SettingsState> = _settings.asStateFlow()

    fun setTracking(enabled: Boolean) {
        prefs.trackingEnabled = enabled
        _settings.update { it.copy(trackingEnabled = enabled) }
        val app = getApplication<Application>()
        if (enabled) TrackingController.start(app) else TrackingController.stop(app)
        refreshWidgets()
    }

    fun setNotifications(enabled: Boolean) {
        prefs.notificationsEnabled = enabled
        _settings.update { it.copy(notificationsEnabled = enabled) }
        TrackingController.applyNotificationSetting(getApplication())
    }

    fun setAppTheme(theme: ColorTheme) {
        prefs.appTheme = theme
        _settings.update { it.copy(appTheme = theme) }
        if (_settings.value.widgetTheme == null) refreshWidgets()
    }

    fun setWidgetTheme(theme: ColorTheme?) {
        prefs.widgetTheme = theme
        _settings.update { it.copy(widgetTheme = theme) }
        refreshWidgets()
    }

    // Sliders update the UI on every movement and are saved once, when released.

    fun previewAppTransparency(value: Float) = _settings.update { it.copy(appTransparency = value) }

    fun previewFrost(value: Float) = _settings.update { it.copy(frost = value) }

    fun previewWidgetTransparency(value: Float) = _settings.update { it.copy(widgetTransparency = value) }

    fun commitSliders() {
        val s = _settings.value
        prefs.appTransparency = s.appTransparency
        prefs.frost = s.frost
        val opacity = 1f - s.widgetTransparency
        if (opacity != prefs.widgetOpacity) {
            prefs.widgetOpacity = opacity
            refreshWidgets()
        }
    }

    fun resetData() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.reset()
            WidgetUpdater.updateAll(getApplication())
        }
    }

    fun setDay(date: LocalDate, counts: Totals) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.setDay(date, ZoneId.systemDefault(), counts)
            WidgetUpdater.updateAll(getApplication())
        }
    }

    fun deleteDay(date: LocalDate) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteDay(date, ZoneId.systemDefault(), System.currentTimeMillis())
            WidgetUpdater.updateAll(getApplication())
        }
    }

    private fun refreshWidgets() {
        viewModelScope.launch { WidgetUpdater.updateAll(getApplication()) }
    }

    private companion object {
        const val REFRESH_MS = 30_000L
    }
}
