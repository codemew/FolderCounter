package com.codemew.foldercounter.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/** Plain SQLite keeps the app small: one append-only table of hinge transitions. */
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
    }
}
