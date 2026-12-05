package com.codemew.foldercounter.tracking

import com.codemew.foldercounter.data.EventType

/**
 * Turns raw hinge readings into fold / unfold transitions.
 *
 * Hinge angle: 0° is fully closed, 180° is flat. Two thresholds with a gap between them (hysteresis)
 * stop sensor jitter around a single threshold from being counted as many folds:
 *  - the device counts as **folded** once the angle drops to [closeAngle] or below;
 *  - it counts as **unfolded** once the angle rises to [openAngle] or above;
 *  - readings in between keep the previous state.
 *
 * @param initialFolded the last state recorded before this instance existed (for example before a reboot),
 *   or null. If the first reading disagrees with it, that change is reported as a transition, because it
 *   really happened while nothing was listening.
 */
class FoldStateMachine(
    initialFolded: Boolean?,
    private val closeAngle: Float = DEFAULT_CLOSE_ANGLE,
    private val openAngle: Float = DEFAULT_OPEN_ANGLE,
) {
    init {
        require(closeAngle < openAngle) { "closeAngle must be below openAngle" }
    }

    var folded: Boolean? = initialFolded
        private set

    /** Feeds a hinge angle in degrees; returns the transition it caused, if any. */
    fun onAngle(degrees: Float): EventType? {
        val next = when {
            degrees <= closeAngle -> true
            degrees >= openAngle -> false
            // In the hysteresis band: keep the current state, or pick the nearer side if there is none yet.
            else -> folded ?: (degrees < (closeAngle + openAngle) / 2f)
        }
        return onFolded(next)
    }

    /** Feeds an already-classified state (used when no hinge angle is available). */
    fun onFolded(next: Boolean): EventType? {
        val previous = folded
        folded = next
        return when {
            previous == null || previous == next -> null
            next -> EventType.FOLD
            else -> EventType.UNFOLD
        }
    }

    companion object {
        const val DEFAULT_CLOSE_ANGLE = 25f
        const val DEFAULT_OPEN_ANGLE = 55f

        /** Angles above this are shown as "flat"; between the open threshold and this, "Flex mode". */
        const val FLAT_ANGLE = 150f
    }
}
