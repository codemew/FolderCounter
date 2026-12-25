package com.codemew.foldercounter.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Plain SQLite keeps the app small: one table of hinge transitions, plus markers around deleted days.
 * The type column holds an [EventType.code] for a real fold or unfold, and one of the higher codes for a marker.
 */
internal class FoldDatabase(context: Context) :
    SQLiteOpenHelper(context, "folds.db", null, VERSION) {

    init {
        setWriteAheadLoggingEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE (
                _id INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_TS INTEGER NOT NULL,
                $COL_TYPE INTEGER NOT NULL,
                $COL_ANGLE REAL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_events_ts ON $TABLE($COL_TS)")
        db.execSQL("CREATE INDEX idx_events_type_ts ON $TABLE($COL_TYPE, $COL_TS)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    companion object {
        const val VERSION = 1
        const val TABLE = "events"
        const val COL_TS = "ts"
        const val COL_TYPE = "type"
        const val COL_ANGLE = "angle"

        /** Selects real folds and unfolds, not the markers around deleted days. */
        const val IS_EVENT = "$COL_TYPE < 2"
        private const val CODE_GAP_START = 2
        private const val CODE_GAP_END_FOLDED = 3
        private const val CODE_GAP_END_UNFOLDED = 4

        fun codeOf(entry: HistoryEntry): Int = when (entry) {
            is FoldEvent -> entry.type.code
            is GapStart -> CODE_GAP_START
            is GapEnd -> if (entry.state == EventType.FOLD) CODE_GAP_END_FOLDED else CODE_GAP_END_UNFOLDED
        }

        fun entryOf(timestamp: Long, code: Int): HistoryEntry = when (code) {
            CODE_GAP_START -> GapStart(timestamp)
            CODE_GAP_END_FOLDED -> GapEnd(timestamp, EventType.FOLD)
            CODE_GAP_END_UNFOLDED -> GapEnd(timestamp, EventType.UNFOLD)
            else -> FoldEvent(timestamp, EventType.fromCode(code))
        }
    }
}
