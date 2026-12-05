package com.codemew.foldercounter.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.codemew.foldercounter.data.DashboardStats
import com.codemew.foldercounter.data.FoldRepository
import com.codemew.foldercounter.data.Prefs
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
import java.time.ZoneId

data class SettingsState(val trackingEnabled: Boolean, val widgetOpacity: Float)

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

    private val _settings = MutableStateFlow(SettingsState(prefs.trackingEnabled, prefs.widgetOpacity))
    val settings: StateFlow<SettingsState> = _settings.asStateFlow()

    fun setTracking(enabled: Boolean) {
        prefs.trackingEnabled = enabled
        _settings.update { it.copy(trackingEnabled = enabled) }
        val app = getApplication<Application>()
        if (enabled) TrackingController.start(app) else TrackingController.stop(app)
        refreshWidgets()
    }

    /** Live slider movement: only updates the UI. */
    fun previewWidgetOpacity(value: Float) {
        _settings.update { it.copy(widgetOpacity = value) }
    }

    /** Slider released: persist and push to widgets once. */
    fun commitWidgetOpacity() {
        prefs.widgetOpacity = _settings.value.widgetOpacity
        refreshWidgets()
    }

    fun resetData() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.reset()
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
