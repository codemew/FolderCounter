package com.codemew.foldercounter.tracking

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.view.Display

/** A source of fold signals. Implementations are event driven: nothing polls. */
interface FoldDetector {
    val source: DetectionSource

    fun start(listener: Listener)

    fun stop()

    interface Listener {
        fun onHingeAngle(degrees: Float)

        fun onFoldedState(folded: Boolean)
    }

    companion object {
        /** Prefers the hinge angle sensor (every Samsung foldable has one), else falls back to screen shape. */
        fun create(context: Context): FoldDetector =
            HingeAngleDetector.create(context) ?: DisplayShapeDetector(context)

        fun hasHingeSensor(context: Context): Boolean =
            context.getSystemService(SensorManager::class.java)?.getDefaultSensor(Sensor.TYPE_HINGE_ANGLE) != null
    }
}

/**
 * Listens to [Sensor.TYPE_HINGE_ANGLE], an on-change sensor: it only reports while the hinge moves,
 * so it costs next to nothing while the phone sits still. The wake-up variant is used when present
 * so a fold made while the screen is off is still delivered.
 */
class HingeAngleDetector private constructor(
    private val sensorManager: SensorManager,
    private val sensor: Sensor,
) : FoldDetector, SensorEventListener {

    override val source = DetectionSource.HINGE_SENSOR
    private var listener: FoldDetector.Listener? = null

    override fun start(listener: FoldDetector.Listener) {
        this.listener = listener
        sensorManager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_NORMAL, Handler(Looper.getMainLooper()))
    }

    override fun stop() {
        sensorManager.unregisterListener(this)
        listener = null
    }

    override fun onSensorChanged(event: SensorEvent) {
        val angle = event.values.firstOrNull() ?: return
        listener?.onHingeAngle(angle)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    companion object {
        fun create(context: Context): HingeAngleDetector? {
            val manager = context.getSystemService(SensorManager::class.java) ?: return null
            val sensor = manager.getDefaultSensor(Sensor.TYPE_HINGE_ANGLE, true)
                ?: manager.getDefaultSensor(Sensor.TYPE_HINGE_ANGLE)
                ?: return null
            return HingeAngleDetector(manager, sensor)
        }
    }
}

/**
 * Fallback for devices without a hinge sensor. On book-style foldables the default display switches
 * between the tall cover screen and the near-square inner screen, so its aspect ratio tells the state.
 * On a regular phone the ratio never changes, so nothing is ever counted.
 */
class DisplayShapeDetector(context: Context) : FoldDetector, DisplayManager.DisplayListener {

    override val source = DetectionSource.DISPLAY
    private val displayManager = context.getSystemService(DisplayManager::class.java)
    private var listener: FoldDetector.Listener? = null

    override fun start(listener: FoldDetector.Listener) {
        this.listener = listener
        displayManager.registerDisplayListener(this, Handler(Looper.getMainLooper()))
        emit()
    }

    override fun stop() {
        displayManager.unregisterDisplayListener(this)
        listener = null
    }

    override fun onDisplayChanged(displayId: Int) {
        if (displayId == Display.DEFAULT_DISPLAY) emit()
    }

    override fun onDisplayAdded(displayId: Int) = Unit

    override fun onDisplayRemoved(displayId: Int) = Unit

    private fun emit() {
        val mode = displayManager.getDisplay(Display.DEFAULT_DISPLAY)?.mode ?: return
        val long = maxOf(mode.physicalWidth, mode.physicalHeight).toFloat()
        val short = minOf(mode.physicalWidth, mode.physicalHeight).toFloat()
        if (short <= 0f) return
        listener?.onFoldedState(long / short > COVER_SCREEN_MIN_RATIO)
    }

    private companion object {
        /** Inner screens of book-style foldables are about 1.1–1.3:1; cover screens 2.1:1 and taller. */
        const val COVER_SCREEN_MIN_RATIO = 1.75f
    }
}
