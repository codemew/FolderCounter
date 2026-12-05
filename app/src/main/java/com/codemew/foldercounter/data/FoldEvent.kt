package com.codemew.foldercounter.data

/** What happened at a hinge transition. [FOLD] means the device became folded (closed). */
enum class EventType(val code: Int) {
    FOLD(0),
    UNFOLD(1);

    companion object {
        fun fromCode(code: Int): EventType = if (code == FOLD.code) FOLD else UNFOLD
    }
}

data class FoldEvent(val timestamp: Long, val type: EventType)
