package com.codemew.foldercounter.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Plain SQLite keeps the app small. The events table holds every hinge transition; its type column is an
 * [EventType.code] for a counted fold or unfold, and one of the higher codes for a [GapStart] or [StateMark].
 * The day table holds the numbers set by hand, which add to whatever is still counted in the events of that day.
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
        createDayTable(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) createDayTable(db)
    }

    private fun createDayTable(db: SQLiteDatabase) = db.execSQL(
        """
        CREATE TABLE $DAY_TABLE (
            $COL_DAY INTEGER PRIMARY KEY,
            $COL_FOLDS INTEGER NOT NULL,
            $COL_UNFOLDS INTEGER NOT NULL
        )
        """.trimIndent()
    )

    companion object {
        const val VERSION = 2
        const val TABLE = "events"
        const val COL_TS = "ts"
        const val COL_TYPE = "type"
        const val COL_ANGLE = "angle"

        const val DAY_TABLE = "day_counts"

        /** Days since 1970-01-01, as in [java.time.LocalDate.toEpochDay]. */
        const val COL_DAY = "day"
        const val COL_FOLDS = "folds"
        const val COL_UNFOLDS = "unfolds"

        /** Selects counted folds and unfolds only. */
        const val IS_EVENT = "$COL_TYPE < 2"
        private const val CODE_GAP_START = 2

        /** Added to an [EventType.code], gives the code of a [StateMark] with that state. */
        const val MARK_OFFSET = 3

        fun codeOf(entry: HistoryEntry): Int = when (entry) {
            is FoldEvent -> entry.type.code
            is GapStart -> CODE_GAP_START
            is StateMark -> entry.state.code + MARK_OFFSET
        }

        fun entryOf(timestamp: Long, code: Int): HistoryEntry = when {
            code < CODE_GAP_START -> FoldEvent(timestamp, EventType.fromCode(code))
            code == CODE_GAP_START -> GapStart(timestamp)
            else -> StateMark(timestamp, EventType.fromCode(code - MARK_OFFSET))
        }
    }
}
