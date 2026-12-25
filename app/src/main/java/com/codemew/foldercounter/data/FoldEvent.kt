package com.codemew.foldercounter.data

/** What happened at a hinge transition. [FOLD] means the device became folded (closed). */
enum class EventType(val code: Int) {
    FOLD(0),
    UNFOLD(1);

    companion object {
        fun fromCode(code: Int): EventType = if (code == FOLD.code) FOLD else UNFOLD
    }
}

/** How long a position has to last to be real. Hinge readings that change back sooner are treated as false. */
const val MIN_STATE_MS = 1_000L

/** One stored row. In time order, the rows say which state the device was in, and since when. */
sealed interface HistoryEntry {
    val timestamp: Long

    /** The state from [timestamp] on (the type of the event that led to it), or null if it isn't known. */
    val state: EventType?
}

/** A counted fold or unfold. */
data class FoldEvent(override val timestamp: Long, val type: EventType) : HistoryEntry {
    override val state: EventType get() = type
}

/** Start of a day whose records were deleted. Without it, the state before that day would seem to last through it. */
data class GapStart(override val timestamp: Long) : HistoryEntry {
    override val state: EventType? get() = null
}

/**
 * The state is known from here on, but this counts as neither a fold nor an unfold. Used at the end of a deleted day,
 * and in place of the events of a day whose numbers were set by hand.
 */
data class StateMark(override val timestamp: Long, override val state: EventType) : HistoryEntry
