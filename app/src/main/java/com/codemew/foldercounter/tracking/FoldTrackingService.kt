package com.codemew.foldercounter.tracking

import android.app.Notification
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import com.codemew.foldercounter.data.EventType
import com.codemew.foldercounter.data.FoldRepository
import com.codemew.foldercounter.data.Prefs
import com.codemew.foldercounter.data.Totals
import com.codemew.foldercounter.data.startMillis
import com.codemew.foldercounter.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

/**
 * Keeps one sensor listener alive while the app is closed. It does no polling and holds no wake locks:
 * the hinge sensor only reports while the hinge moves, and each transition costs one row insert
 * plus a widget refresh.
 */
class FoldTrackingService : Service(), FoldDetector.Listener {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** One writer thread keeps inserts in order without blocking the sensor callback. */
    private val writer = Dispatchers.IO.limitedParallelism(1)

    private lateinit var repository: FoldRepository
    private lateinit var prefs: Prefs
    private lateinit var machine: FoldStateMachine
    private var detector: FoldDetector? = null
    @Volatile private var today: Totals? = null

    override fun onCreate() {
        super.onCreate()
        repository = FoldRepository.get(this)
        prefs = Prefs(this)
        machine = FoldStateMachine(initialFolded = prefs.lastFolded)
        goForeground(TrackingNotification.build(this, null))

        val detector = FoldDetector.create(this).also { detector = it }
        LiveState.update { LiveFoldState(running = true, source = detector.source, folded = machine.folded) }
        detector.start(this)
        refreshNotification()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Every startForegroundService() call must be answered with startForeground(), even when already running.
        goForeground(TrackingNotification.build(this, today))
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        detector?.stop()
        detector = null
        scope.cancel()
        LiveState.update { it.copy(running = false, source = DetectionSource.NONE, angle = null) }
        super.onDestroy()
    }

    override fun onHingeAngle(degrees: Float) {
        val transition = machine.onAngle(degrees)
        LiveState.update { it.copy(angle = degrees, folded = machine.folded) }
        afterReading(transition, degrees)
    }

    override fun onFoldedState(folded: Boolean) {
        val transition = machine.onFolded(folded)
        LiveState.update { it.copy(folded = machine.folded) }
        afterReading(transition, null)
    }

    private fun afterReading(transition: EventType?, angle: Float?) {
        val folded = machine.folded
        if (folded != null && folded != prefs.lastFolded) prefs.lastFolded = folded
        if (transition == null) return

        val timestamp = System.currentTimeMillis()
        scope.launch(writer) {
            repository.record(transition, timestamp, angle)
            WidgetUpdater.updateAll(applicationContext)
            refreshNotificationNow()
        }
    }

    private fun refreshNotification() {
        scope.launch(writer) { refreshNotificationNow() }
    }

    private fun refreshNotificationNow() {
        val zone = ZoneId.systemDefault()
        val counts = repository.countsSince(LocalDate.now(zone).startMillis(zone))
        today = counts
        TrackingNotification.notify(this, TrackingNotification.build(this, counts))
    }

    private fun goForeground(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(TrackingNotification.ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(TrackingNotification.ID, notification)
        }
    }
}
