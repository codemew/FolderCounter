package com.codemew.foldercounter.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import com.codemew.foldercounter.data.FoldDatabase.Companion.COL_ANGLE
import com.codemew.foldercounter.data.FoldDatabase.Companion.COL_TS
import com.codemew.foldercounter.data.FoldDatabase.Companion.COL_TYPE
import com.codemew.foldercounter.data.FoldDatabase.Companion.TABLE
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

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
        val values = ContentValues(3).apply {
            put(COL_TS, timestamp)
            put(COL_TYPE, type.code)
            if (angle != null) put(COL_ANGLE, angle) else putNull(COL_ANGLE)
        }
        db.insert(TABLE, null, values)
        _changes.update { it + 1 }
    }

    fun reset() {
        db.delete(TABLE, null, null)
        _changes.update { it + 1 }
    }

    fun totals(): Totals {
        var folds = 0
        var unfolds = 0
        db.rawQuery("SELECT $COL_TYPE, COUNT(*) FROM $TABLE GROUP BY $COL_TYPE", null).use { c ->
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
            "SELECT $COL_TYPE, COUNT(*) FROM $TABLE WHERE $COL_TS >= ? GROUP BY $COL_TYPE",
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

        val window = eventsSince(windowStart)
        val stateBeforeWindow = lastTypeBefore(windowStart)
        val todayEvents = window.filter { it.timestamp >= startOfToday }
        val stateAtStartOfToday = window.lastOrNull { it.timestamp < startOfToday }?.type ?: stateBeforeWindow

        val totals = totals()
        val history = streamHistory(now)
        val trackingSince = history.firstTimestamp
        val daysTracked = trackingSince?.let {
            val first = Instant.ofEpochMilli(it).atZone(zone).toLocalDate()
            ChronoUnit.DAYS.between(first, today) + 1
        } ?: 0L

        return DashboardStats(
            totalFolds = totals.folds,
            totalUnfolds = totals.unfolds,
            todayFolds = todayEvents.count { it.type == EventType.FOLD },
            todayUnfolds = todayEvents.count { it.type == EventType.UNFOLD },
            yesterdayUnfolds = window.count {
                it.type == EventType.UNFOLD && it.timestamp >= startOfYesterday && it.timestamp < startOfToday
            },
            today = timeInStates(stateAtStartOfToday, todayEvents, startOfToday, now),
            allTime = history.durations,
            hourlyUnfoldsToday = hourlyCounts(todayEvents, EventType.UNFOLD, zone),
            lastSevenDays = dailyCounts(window, today, 7, zone),
            avgUnfoldsPerDay = if (daysTracked > 0) totals.unfolds.toDouble() / daysTracked else 0.0,
            peakDay = peakDay(),
            longestUnfoldedMs = history.longestUnfoldedMs,
            avgUnfoldedSessionMs = history.avgUnfoldedSessionMs,
            mostActiveHour = mostActiveHour(),
            trackingSince = trackingSince,
            recent = recentEvents(RECENT_LIMIT),
        )
    }

    private fun eventsSince(since: Long): List<FoldEvent> =
        db.rawQuery(
            "SELECT $COL_TS, $COL_TYPE FROM $TABLE WHERE $COL_TS >= ? ORDER BY $COL_TS ASC",
            arrayOf(since.toString()),
        ).use { c ->
            buildList(c.count) {
                while (c.moveToNext()) add(FoldEvent(c.getLong(0), EventType.fromCode(c.getInt(1))))
            }
        }

    private fun lastTypeBefore(before: Long): EventType? =
        db.rawQuery(
            "SELECT $COL_TYPE FROM $TABLE WHERE $COL_TS < ? ORDER BY $COL_TS DESC LIMIT 1",
            arrayOf(before.toString()),
        ).use { c -> if (c.moveToFirst()) EventType.fromCode(c.getInt(0)) else null }

    private fun recentEvents(limit: Int): List<FoldEvent> =
        db.rawQuery("SELECT $COL_TS, $COL_TYPE FROM $TABLE ORDER BY $COL_TS DESC LIMIT $limit", null).use { c ->
            buildList(c.count) {
                while (c.moveToNext()) add(FoldEvent(c.getLong(0), EventType.fromCode(c.getInt(1))))
            }
        }

    private fun streamHistory(now: Long): SessionAccumulator.Result {
        val acc = SessionAccumulator()
        db.rawQuery("SELECT $COL_TS, $COL_TYPE FROM $TABLE ORDER BY $COL_TS ASC", null).use { c ->
            while (c.moveToNext()) acc.add(c.getLong(0), EventType.fromCode(c.getInt(1)))
        }
        return acc.finish(now)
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
        /** One more than shown, so the oldest visible row can still say how long the previous state lasted. */
        const val RECENT_LIMIT = 16

        @Volatile
        private var instance: FoldRepository? = null

        fun get(context: Context): FoldRepository =
            instance ?: synchronized(this) {
                instance ?: FoldRepository(context).also { instance = it }
            }
    }
}

fun LocalDate.startMillis(zone: ZoneId): Long = atStartOfDay(zone).toInstant().toEpochMilli()
