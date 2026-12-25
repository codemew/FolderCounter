package com.codemew.foldercounter.tracking

import android.app.Notification
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.util.Log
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

    private val handler = Handler(Looper.getMainLooper())
    private val settle = Runnable { afterReading(machine.settle(SystemClock.elapsedRealtime())) }

    override fun onCreate() {
        super.onCreate()
        repository = FoldRepository.get(this)
        prefs = Prefs(this)
        machine = FoldStateMachine(initialFolded = prefs.lastFolded)

        val detector = FoldDetector.create(this).also { detector = it }
        LiveState.update { LiveFoldState(running = true, source = detector.source, folded = machine.folded) }
        detector.start(this)
        // Every write, including deletions made in the app, changes today's counts in the notification.
        scope.launch(writer) { repository.changes.collect { refreshNotificationNow() } }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Each start says how it was made (TrackingController.start), so a startForegroundService() call is always
        // answered with startForeground(), even if the setting changed since. A restart by the system after the
        // process was killed carries no intent and follows the setting.
        val foreground = intent?.getBooleanExtra(EXTRA_FOREGROUND, true) ?: prefs.notificationsEnabled
        if (foreground) {
            goForeground(TrackingNotification.build(this, today), required = intent != null)
        } else {
            // Notifications are off: keep counting as a background service and take the notification away.
            stopForeground(STOP_FOREGROUND_REMOVE)
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        handler.removeCallbacks(settle)
        detector?.stop()
        detector = null
        scope.cancel()
        LiveState.update { it.copy(running = false, source = DetectionSource.NONE, angle = null) }
        super.onDestroy()
    }

    override fun onHingeAngle(degrees: Float, at: Long) {
        val transition = machine.onAngle(degrees, at)
        LiveState.update {
            it.copy(angle = if (FoldStateMachine.isValid(degrees)) degrees else it.angle, folded = machine.reading)
        }
        afterReading(transition)
    }

    override fun onFoldedState(folded: Boolean, at: Long) {
        val transition = machine.onFolded(folded, at)
        LiveState.update { it.copy(folded = machine.reading) }
        afterReading(transition)
    }

    private fun afterReading(transition: FoldStateMachine.Transition?) {
        // The sensor goes quiet when the hinge stops, so a timer confirms the last change. If the phone falls
        // asleep first, the timer (or the next reading) confirms it on waking, still with its original time.
        handler.removeCallbacks(settle)
        machine.settlesAt?.let { handler.postDelayed(settle, (it - SystemClock.elapsedRealtime()).coerceAtLeast(1)) }

        val folded = machine.folded
        if (folded != null && folded != prefs.lastFolded) prefs.lastFolded = folded
        if (transition == null) return

        val timestamp = System.currentTimeMillis() - (SystemClock.elapsedRealtime() - transition.at)
        scope.launch(writer) {
            repository.record(transition.type, timestamp, transition.angle)
            WidgetUpdater.updateAll(applicationContext)
        }
    }

    private fun refreshNotificationNow() {
        val zone = ZoneId.systemDefault()
        val counts = repository.countsSince(LocalDate.now(zone).startMillis(zone))
        today = counts
        TrackingNotification.notify(this, TrackingNotification.build(this, counts))
    }

    companion object {
        /** Boolean: whether this start was made with startForegroundService(). */
        const val EXTRA_FOREGROUND = "foreground"
        private const val TAG = "FoldTracking"
    }

    /**
     * [required]: the start came from startForegroundService(), which Android only allows when it may run in the
     * foreground. A restart by the system may not be allowed to; it then keeps counting in the background.
     */
    private fun goForeground(notification: Notification, required: Boolean) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(TrackingNotification.ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(TrackingNotification.ID, notification)
            }
        } catch (e: IllegalStateException) {
            if (required) throw e
            Log.w(TAG, "Not allowed to return to the foreground; counting continues in the background", e)
        }
    }
}
