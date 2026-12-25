package com.codemew.foldercounter.tracking

import com.codemew.foldercounter.data.EventType
import com.codemew.foldercounter.data.MIN_STATE_MS

/**
 * Turns raw hinge readings into fold / unfold transitions.
 *
 * Hinge angle: 0° is fully closed, 180° is flat. Two filters keep false readings out of the count:
 *
 * 1. **Two thresholds with a gap between them** (hysteresis), so jitter around one angle isn't many folds:
 *    the reading is *folded* at [closeAngle] or below, *unfolded* at [openAngle] or above, and unchanged in between.
 * 2. **A change must last** [confirmMs]. Hinge sensors can report a wrong position for a moment (a magnet nearby is
 *    a known cause), and without this each such blip counted as a fold plus an unfold. A change that reverses sooner
 *    is dropped, both halves of it.
 *
 * Times are in milliseconds on any clock that keeps running while the phone sleeps. A confirmed change is
 * reported with the time it began, not the time it was confirmed. The sensor goes quiet once the hinge stops,
 * so the owner has to call [settle] when [settlesAt] is reached.
 *
 * @param initialFolded the last state recorded before this instance existed (for example before a reboot),
 *   or null. If the readings disagree with it, that change is reported as a transition, because it
 *   really happened while nothing was listening.
 */
class FoldStateMachine(
    initialFolded: Boolean?,
    private val closeAngle: Float = DEFAULT_CLOSE_ANGLE,
    private val openAngle: Float = DEFAULT_OPEN_ANGLE,
    private val confirmMs: Long = MIN_STATE_MS,
) {
    init {
        require(closeAngle < openAngle) { "closeAngle must be below openAngle" }
    }

    /** A confirmed change: what happened, when it began, and the angle that started it (if known). */
    data class Transition(val type: EventType, val at: Long, val angle: Float? = null)

    /** The confirmed state. */
    var folded: Boolean? = initialFolded
        private set

    /** What the latest reading says. Differs from [folded] while a change is waiting to be confirmed. */
    var reading: Boolean? = initialFolded
        private set

    /** The change waiting to be confirmed. */
    private var candidate: Transition? = null

    /** When the waiting change will count if nothing contradicts it, or null if none is waiting. */
    val settlesAt: Long? get() = candidate?.let { it.at + confirmMs }

    /** Feeds a hinge angle in degrees; returns the transition it confirmed, if any. */
    fun onAngle(degrees: Float, at: Long): Transition? {
        if (!isValid(degrees)) return settle(at)
        val next = when {
            degrees <= closeAngle -> true
            degrees >= openAngle -> false
            // In the hysteresis band: keep the current state, or pick the nearer side if there is none yet.
            else -> reading ?: (degrees < (closeAngle + openAngle) / 2f)
        }
        return onFolded(next, at, degrees)
    }

    /** Feeds an already-classified state (used when no hinge angle is available). */
    fun onFolded(next: Boolean, at: Long, angle: Float? = null): Transition? {
        // The previous reading held until now, which may have been long enough to confirm it.
        val confirmed = settle(at)
        reading = next
        when {
            folded == null -> folded = next
            next == folded -> candidate = null
            candidate == null -> candidate = Transition(if (next) EventType.FOLD else EventType.UNFOLD, at, angle)
        }
        return confirmed
    }

    /** Confirms the waiting change if it has lasted long enough by [now]; returns it if so. */
    fun settle(now: Long): Transition? {
        val change = candidate?.takeIf { now - it.at >= confirmMs } ?: return null
        candidate = null
        folded = change.type == EventType.FOLD
        return change
    }

    companion object {
        const val DEFAULT_CLOSE_ANGLE = 25f
        const val DEFAULT_OPEN_ANGLE = 55f

        /** Angles above this are shown as "flat"; between the open threshold and this, "Flex mode". */
        const val FLAT_ANGLE = 150f

        /** Hinges span 0° to at most 360°; the margin allows for calibration error at the ends. */
        private val VALID_ANGLES = -10f..370f

        /** Whether a hinge can be at this angle at all (NaN is not valid either). */
        fun isValid(degrees: Float): Boolean = degrees in VALID_ANGLES
    }
}
