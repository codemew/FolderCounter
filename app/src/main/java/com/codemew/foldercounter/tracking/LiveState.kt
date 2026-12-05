package com.codemew.foldercounter.tracking

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class DetectionSource { HINGE_SENSOR, DISPLAY, NONE }

enum class Posture { FOLDED, FLEX, FLAT, UNKNOWN }

data class LiveFoldState(
    val running: Boolean = false,
    val source: DetectionSource = DetectionSource.NONE,
    /** Latest hinge angle in degrees, if the device reports one. */
    val angle: Float? = null,
    val folded: Boolean? = null,
) {
    val posture: Posture
        get() = when {
            folded == null -> Posture.UNKNOWN
            folded -> Posture.FOLDED
            angle != null && angle < FoldStateMachine.FLAT_ANGLE -> Posture.FLEX
            else -> Posture.FLAT
        }
}

/** In-process live feed from the tracking service to the UI. */
object LiveState {
    private val _state = MutableStateFlow(LiveFoldState())
    val state: StateFlow<LiveFoldState> = _state.asStateFlow()

    internal fun update(transform: (LiveFoldState) -> LiveFoldState) = _state.update(transform)
}
