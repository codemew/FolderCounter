package com.codemew.foldercounter.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import androidx.core.database.sqlite.transaction
import com.codemew.foldercounter.data.FoldDatabase.Companion.COL_ANGLE
import com.codemew.foldercounter.data.FoldDatabase.Companion.COL_TS
import com.codemew.foldercounter.data.FoldDatabase.Companion.COL_TYPE
import com.codemew.foldercounter.data.FoldDatabase.Companion.IS_EVENT
import com.codemew.foldercounter.data.FoldDatabase.Companion.TABLE
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class Totals(val folds: Int, val unfolds: Int)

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

    /** Deletes every fold and unfold recorded on [date]. For today, counting simply goes on from [now]. */
    fun deleteDay(date: LocalDate, zone: ZoneId, now: Long) {
        val start = date.startMillis(zone)
        val end = date.plusDays(1).startMillis(zone)
        db.transaction {
            val stateAfter = stateBefore(end)
            delete(TABLE, "$COL_TS >= ? AND $COL_TS < ?", arrayOf(start.toString(), end.toString()))
            // Both markers lie inside the day, so neighbouring days can be deleted in any order.
            insertEntry(GapStart(start))
            if (stateAfter != null) insertEntry(GapEnd(now.coerceIn(start, end - 1), stateAfter))
        }
        _changes.update { it + 1 }
    }

    fun reset() {
        db.delete(TABLE, null, null)
        _changes.update { it + 1 }
    }

    fun totals(): Totals {
        var folds = 0
        var unfolds = 0
        db.rawQuery("SELECT $COL_TYPE, COUNT(*) FROM $TABLE WHERE $IS_EVENT GROUP BY $COL_TYPE", null).use { c ->
            while (c.moveToNext()) {
                when (EventType.fromCode(c.getInt(0))) {
                    EventType.FOLD -> folds = c.getInt(1)
                    EventType.UNFOLD -> unfolds = c.getInt(1)
                }
            }
        }
        return Totals(folds, unfolds)
    }

    fun countsSince(since: Long): Totals {
        var folds = 0
        var unfolds = 0
        db.rawQuery(
            "SELECT $COL_TYPE, COUNT(*) FROM $TABLE WHERE $COL_TS >= ? AND $IS_EVENT GROUP BY $COL_TYPE",
            arrayOf(since.toString()),
        ).use { c ->
            while (c.moveToNext()) {
                when (EventType.fromCode(c.getInt(0))) {
                    EventType.FOLD -> folds = c.getInt(1)
                    EventType.UNFOLD -> unfolds = c.getInt(1)
                }
            }
        }
        return Totals(folds, unfolds)
    }

    fun loadDashboard(now: Long, zone: ZoneId): DashboardStats {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val startOfToday = today.startMillis(zone)
        val startOfYesterday = today.minusDays(1).startMillis(zone)
        val windowStart = today.minusDays(6).startMillis(zone)

        val entries = entriesSince(windowStart)
        val window = entries.filterIsInstance<FoldEvent>()
        val todayEvents = window.filter { it.timestamp >= startOfToday }

        val totals = totals()
        val sessions = SessionAccumulator()
        val days = DayAccumulator(zone)
        forEachEntry {
            sessions.add(it)
            days.add(it)
        }
        val history = sessions.finish(now)
        val daysTracked = days.daysTracked(today)

        return DashboardStats(
            totalFolds = totals.folds,
            totalUnfolds = totals.unfolds,
            todayFolds = todayEvents.count { it.type == EventType.FOLD },
            todayUnfolds = todayEvents.count { it.type == EventType.UNFOLD },
            yesterdayUnfolds = window.count {
                it.type == EventType.UNFOLD && it.timestamp >= startOfYesterday && it.timestamp < startOfToday
            },
            today = timeInStates(stateBefore(startOfToday), entries, startOfToday, now),
            allTime = history.durations,
            hourlyUnfoldsToday = hourlyCounts(todayEvents, EventType.UNFOLD, zone),
            lastSevenDays = dailyCounts(window, today, 7, zone),
            avgUnfoldsPerDay = if (daysTracked > 0) totals.unfolds.toDouble() / daysTracked else 0.0,
            peakDay = peakDay(),
            longestUnfoldedMs = history.longestUnfoldedMs,
            avgUnfoldedSessionMs = history.avgUnfoldedSessionMs,
            mostActiveHour = mostActiveHour(),
            trackingSince = history.firstTimestamp,
            recent = recentEntries(RECENT_LIMIT),
            days = days.newestFirst(),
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

    private fun recentEntries(limit: Int): List<HistoryEntry> =
        db.rawQuery("SELECT $COL_TS, $COL_TYPE FROM $TABLE ORDER BY $COL_TS DESC LIMIT $limit", null)
            .use { it.toEntries() }

    /** Streams the whole history, oldest first, without holding it in memory. */
    private inline fun forEachEntry(action: (HistoryEntry) -> Unit) {
        db.rawQuery("SELECT $COL_TS, $COL_TYPE FROM $TABLE ORDER BY $COL_TS ASC", null).use { c ->
            while (c.moveToNext()) action(FoldDatabase.entryOf(c.getLong(0), c.getInt(1)))
        }
    }

    private fun Cursor.toEntries(): List<HistoryEntry> = buildList(count) {
        while (moveToNext()) add(FoldDatabase.entryOf(getLong(0), getInt(1)))
    }

    private fun peakDay(): PeakDay? =
        db.rawQuery(
            """
            SELECT date($COL_TS / 1000, 'unixepoch', 'localtime') AS d, COUNT(*) AS c
            FROM $TABLE WHERE $COL_TYPE = ${EventType.UNFOLD.code}
            GROUP BY d ORDER BY c DESC, d DESC LIMIT 1
            """.trimIndent(),
            null,
        ).use { c ->
            if (!c.moveToFirst()) return null
            runCatching { PeakDay(LocalDate.parse(c.getString(0)), c.getInt(1)) }.getOrNull()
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
        /**
         * More than the app shows, so the oldest visible row can still say how long the previous state lasted,
         * and markers of deleted days (two each) don't crowd out events.
         */
        const val RECENT_LIMIT = 48

        @Volatile
        private var instance: FoldRepository? = null

        fun get(context: Context): FoldRepository =
            instance ?: synchronized(this) {
                instance ?: FoldRepository(context).also { instance = it }
            }
    }
}

fun LocalDate.startMillis(zone: ZoneId): Long = atStartOfDay(zone).toInstant().toEpochMilli()
