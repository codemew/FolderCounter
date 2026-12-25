package com.codemew.foldercounter.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import androidx.core.database.sqlite.transaction
import com.codemew.foldercounter.data.FoldDatabase.Companion.COL_ANGLE
import com.codemew.foldercounter.data.FoldDatabase.Companion.COL_DAY
import com.codemew.foldercounter.data.FoldDatabase.Companion.COL_FOLDS
import com.codemew.foldercounter.data.FoldDatabase.Companion.COL_TS
import com.codemew.foldercounter.data.FoldDatabase.Companion.COL_TYPE
import com.codemew.foldercounter.data.FoldDatabase.Companion.COL_UNFOLDS
import com.codemew.foldercounter.data.FoldDatabase.Companion.DAY_TABLE
import com.codemew.foldercounter.data.FoldDatabase.Companion.IS_EVENT
import com.codemew.foldercounter.data.FoldDatabase.Companion.MARK_OFFSET
import com.codemew.foldercounter.data.FoldDatabase.Companion.TABLE
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class Totals(val folds: Int, val unfolds: Int) {
    operator fun plus(other: Totals) = Totals(folds + other.folds, unfolds + other.unfolds)
}

/**
 * Single source of truth for recorded fold events. All methods do disk I/O: call them off the main thread.
 * The tracking service and the UI live in the same process, so [changes] is enough to keep the UI fresh.
 */
class FoldRepository private constructor(context: Context) {

    private val helper = FoldDatabase(context.applicationContext)
    private val db: SQLiteDatabase get() = helper.writableDatabase

    private val _changes = MutableStateFlow(0L)

    /** Bumped after every write. */
    val changes: StateFlow<Long> = _changes.asStateFlow()

    fun record(type: EventType, timestamp: Long, angle: Float?) {
        insertEntry(FoldEvent(timestamp, type), angle)
        _changes.update { it + 1 }
    }

    private fun insertEntry(entry: HistoryEntry, angle: Float? = null) {
        val values = ContentValues(3).apply {
            put(COL_TS, entry.timestamp)
            put(COL_TYPE, FoldDatabase.codeOf(entry))
            if (angle != null) put(COL_ANGLE, angle) else putNull(COL_ANGLE)
        }
        db.insert(TABLE, null, values)
    }

    /** Deletes everything known about [date]. For today, counting simply goes on from [now]. */
    fun deleteDay(date: LocalDate, zone: ZoneId, now: Long) {
        val start = date.startMillis(zone)
        val end = date.plusDays(1).startMillis(zone)
        db.transaction {
            val stateAfter = stateBefore(end)
            delete(TABLE, IN_RANGE, arrayOf(start.toString(), end.toString()))
            delete(DAY_TABLE, "$COL_DAY = ?", arrayOf(date.toEpochDay().toString()))
            // Both markers lie inside the day, so neighbouring days can be deleted in any order.
            insertEntry(GapStart(start))
            if (stateAfter != null) insertEntry(StateMark(now.coerceIn(start, end - 1), stateAfter))
        }
        _changes.update { it + 1 }
    }

    /**
     * Replaces the counts of [date] with numbers set by hand. The recorded times stay, because they still tell how
     * long the phone was folded and unfolded, but they no longer count. For today, later folds add to [counts].
     */
    fun setDay(date: LocalDate, zone: ZoneId, counts: Totals) {
        val range = arrayOf(date.startMillis(zone).toString(), date.plusDays(1).startMillis(zone).toString())
        val values = ContentValues(3).apply {
            put(COL_DAY, date.toEpochDay())
            put(COL_FOLDS, counts.folds)
            put(COL_UNFOLDS, counts.unfolds)
        }
        db.transaction {
            execSQL("UPDATE $TABLE SET $COL_TYPE = $COL_TYPE + $MARK_OFFSET WHERE $IN_RANGE AND $IS_EVENT", range)
            insertWithOnConflict(DAY_TABLE, null, values, SQLiteDatabase.CONFLICT_REPLACE)
        }
        _changes.update { it + 1 }
    }

    fun reset() {
        db.transaction {
            delete(TABLE, null, null)
            delete(DAY_TABLE, null, null)
        }
        _changes.update { it + 1 }
    }

    fun totals(): Totals = countEvents("1", emptyArray()) + sumSetByHand("1", emptyArray())

    fun countsOn(date: LocalDate, zone: ZoneId): Totals {
        val range = arrayOf(date.startMillis(zone).toString(), date.plusDays(1).startMillis(zone).toString())
        return countEvents(IN_RANGE, range) + sumSetByHand("$COL_DAY = ?", arrayOf(date.toEpochDay().toString()))
    }

    private fun countEvents(where: String, args: Array<String>): Totals {
        var folds = 0
        var unfolds = 0
        db.rawQuery("SELECT $COL_TYPE, COUNT(*) FROM $TABLE WHERE $where AND $IS_EVENT GROUP BY $COL_TYPE", args).use { c ->
            while (c.moveToNext()) {
                when (EventType.fromCode(c.getInt(0))) {
                    EventType.FOLD -> folds = c.getInt(1)
                    EventType.UNFOLD -> unfolds = c.getInt(1)
                }
            }
        }
        return Totals(folds, unfolds)
    }

    private fun sumSetByHand(where: String, args: Array<String>): Totals =
        db.rawQuery("SELECT TOTAL($COL_FOLDS), TOTAL($COL_UNFOLDS) FROM $DAY_TABLE WHERE $where", args).use { c ->
            c.moveToFirst()
            Totals(c.getInt(0), c.getInt(1))
        }

    private fun daysSetByHand(): Map<LocalDate, Totals> =
        db.rawQuery("SELECT $COL_DAY, $COL_FOLDS, $COL_UNFOLDS FROM $DAY_TABLE", null).use { c ->
            buildMap { while (c.moveToNext()) put(LocalDate.ofEpochDay(c.getLong(0)), Totals(c.getInt(1), c.getInt(2))) }
        }

    fun loadDashboard(now: Long, zone: ZoneId): DashboardStats {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val startOfToday = today.startMillis(zone)

        val sessions = SessionAccumulator()
        val dayAccumulator = DayAccumulator(zone, daysSetByHand())
        val recent = RecentAccumulator(RECENT_LIMIT)
        forEachEntry {
            sessions.add(it)
            dayAccumulator.add(it)
            recent.add(it)
        }
        val history = sessions.finish(now)
        val days = dayAccumulator.newestFirst()
        val daysTracked = dayAccumulator.daysTracked(today)
        val lastSevenDays = lastDays(days, today, 7)
        val totals = Totals(days.sumOf { it.folds }, days.sumOf { it.unfolds })
        val todayEntries = entriesSince(startOfToday)

        return DashboardStats(
            totalFolds = totals.folds,
            totalUnfolds = totals.unfolds,
            todayFolds = lastSevenDays[6].folds,
            todayUnfolds = lastSevenDays[6].unfolds,
            yesterdayUnfolds = lastSevenDays[5].unfolds,
            today = timeInStates(stateBefore(startOfToday), todayEntries, startOfToday, now),
            allTime = history.durations,
            hourlyUnfoldsToday = hourlyCounts(todayEntries.filterIsInstance<FoldEvent>(), EventType.UNFOLD, zone),
            lastSevenDays = lastSevenDays,
            avgUnfoldsPerDay = if (daysTracked > 0) totals.unfolds.toDouble() / daysTracked else 0.0,
            longestUnfoldedMs = history.longestUnfoldedMs,
            avgUnfoldedSessionMs = history.avgUnfoldedSessionMs,
            mostActiveHour = mostActiveHour(),
            recent = recent.newestFirst(),
            lastEvent = recent.lastEntry as? FoldEvent,
            days = days,
        )
    }

    private fun entriesSince(since: Long): List<HistoryEntry> =
        db.rawQuery(
            "SELECT $COL_TS, $COL_TYPE FROM $TABLE WHERE $COL_TS >= ? ORDER BY $COL_TS ASC",
            arrayOf(since.toString()),
        ).use { it.toEntries() }

    private fun stateBefore(before: Long): EventType? =
        db.rawQuery(
            "SELECT $COL_TS, $COL_TYPE FROM $TABLE WHERE $COL_TS < ? ORDER BY $COL_TS DESC LIMIT 1",
            arrayOf(before.toString()),
        ).use { it.toEntries().firstOrNull()?.state }

    /** Streams the whole history, oldest first, without holding it in memory. */
    private inline fun forEachEntry(action: (HistoryEntry) -> Unit) {
        db.rawQuery("SELECT $COL_TS, $COL_TYPE FROM $TABLE ORDER BY $COL_TS ASC", null).use { c ->
            while (c.moveToNext()) action(FoldDatabase.entryOf(c.getLong(0), c.getInt(1)))
        }
    }

    private fun Cursor.toEntries(): List<HistoryEntry> = buildList(count) {
        while (moveToNext()) add(FoldDatabase.entryOf(getLong(0), getInt(1)))
    }

    private fun mostActiveHour(): Int? =
        db.rawQuery(
            """
            SELECT CAST(strftime('%H', $COL_TS / 1000, 'unixepoch', 'localtime') AS INTEGER) AS h, COUNT(*) AS c
            FROM $TABLE WHERE $COL_TYPE = ${EventType.UNFOLD.code}
            GROUP BY h ORDER BY c DESC LIMIT 1
            """.trimIndent(),
            null,
        ).use { c -> if (c.moveToFirst()) c.getInt(0) else null }

    companion object {
        private const val RECENT_LIMIT = 15

        /** Selects events from the first argument up to, but not including, the second. */
        private const val IN_RANGE = "$COL_TS >= ? AND $COL_TS < ?"

        @Volatile
        private var instance: FoldRepository? = null

        fun get(context: Context): FoldRepository =
            instance ?: synchronized(this) {
                instance ?: FoldRepository(context).also { instance = it }
            }
    }
}

fun LocalDate.startMillis(zone: ZoneId): Long = atStartOfDay(zone).toInstant().toEpochMilli()
