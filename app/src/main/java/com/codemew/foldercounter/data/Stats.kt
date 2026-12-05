package com.codemew.foldercounter.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

data class DayCount(val date: LocalDate, val folds: Int, val unfolds: Int)

data class StateDurations(val foldedMs: Long = 0, val unfoldedMs: Long = 0) {
    val totalMs: Long get() = foldedMs + unfoldedMs
}

data class PeakDay(val date: LocalDate, val unfolds: Int)

/** Everything the dashboard shows, computed in one pass on a background thread. */
data class DashboardStats(
    val totalFolds: Int,
    val totalUnfolds: Int,
    val todayFolds: Int,
    val todayUnfolds: Int,
    val yesterdayUnfolds: Int,
    val today: StateDurations,
    val allTime: StateDurations,
    /** 24 entries, index = hour of day. */
    val hourlyUnfoldsToday: List<Int>,
    /** Oldest first; the last entry is today. */
    val lastSevenDays: List<DayCount>,
    val avgUnfoldsPerDay: Double,
    val peakDay: PeakDay?,
    val longestUnfoldedMs: Long,
    val avgUnfoldedSessionMs: Long,
    val mostActiveHour: Int?,
    val trackingSince: Long?,
    /** Newest first. */
    val recent: List<FoldEvent>,
) {
    val lastEvent: FoldEvent? get() = recent.firstOrNull()

    companion object {
        fun empty(today: LocalDate): DashboardStats = DashboardStats(
            totalFolds = 0,
            totalUnfolds = 0,
            todayFolds = 0,
            todayUnfolds = 0,
            yesterdayUnfolds = 0,
            today = StateDurations(),
            allTime = StateDurations(),
            hourlyUnfoldsToday = List(24) { 0 },
            lastSevenDays = (6 downTo 0).map { DayCount(today.minusDays(it.toLong()), 0, 0) },
            avgUnfoldsPerDay = 0.0,
            peakDay = null,
            longestUnfoldedMs = 0,
            avgUnfoldedSessionMs = 0,
            mostActiveHour = null,
            trackingSince = null,
            recent = emptyList(),
        )
    }
}

/**
 * Time spent folded and unfolded inside `[from, to)`.
 *
 * @param initial the state the device was in at [from] (the type of the last event before it), or null if unknown.
 * @param events chronologically sorted events; ones before [from] only update the starting state.
 */
fun timeInStates(initial: EventType?, events: List<FoldEvent>, from: Long, to: Long): StateDurations {
    var folded = 0L
    var unfolded = 0L
    var state = initial
    var cursor = from

    fun accrue(until: Long) {
        val span = minOf(until, to) - cursor
        if (span <= 0) return
        when (state) {
            EventType.FOLD -> folded += span
            EventType.UNFOLD -> unfolded += span
            null -> Unit
        }
    }

    for (event in events) {
        if (event.timestamp < from) {
            state = event.type
            continue
        }
        if (event.timestamp >= to) break
        accrue(event.timestamp)
        cursor = event.timestamp
        state = event.type
    }
    accrue(to)
    return StateDurations(folded, unfolded)
}

/** Fold/unfold counts per local day for the [days] days ending on [endDate] (inclusive), oldest first. */
fun dailyCounts(events: List<FoldEvent>, endDate: LocalDate, days: Int, zone: ZoneId): List<DayCount> {
    val start = endDate.minusDays(days - 1L)
    val folds = IntArray(days)
    val unfolds = IntArray(days)
    for (event in events) {
        val date = Instant.ofEpochMilli(event.timestamp).atZone(zone).toLocalDate()
        val index = ChronoUnit.DAYS.between(start, date).toInt()
        if (index !in 0 until days) continue
        when (event.type) {
            EventType.FOLD -> folds[index]++
            EventType.UNFOLD -> unfolds[index]++
        }
    }
    return List(days) { DayCount(start.plusDays(it.toLong()), folds[it], unfolds[it]) }
}

/** Number of [type] events per local hour of day (24 entries). */
fun hourlyCounts(events: List<FoldEvent>, type: EventType, zone: ZoneId): List<Int> {
    val hours = IntArray(24)
    for (event in events) {
        if (event.type != type) continue
        hours[Instant.ofEpochMilli(event.timestamp).atZone(zone).hour]++
    }
    return hours.toList()
}

/**
 * Streams the whole event history once (without holding it in memory) to derive
 * all-time durations and unfolded-session statistics.
 */
class SessionAccumulator {
    private var lastType: EventType? = null
    private var lastTimestamp = 0L
    private var foldedMs = 0L
    private var unfoldedMs = 0L
    private var longestUnfoldedMs = 0L
    private var completedSessions = 0
    private var completedSessionMs = 0L

    var firstTimestamp: Long? = null
        private set

    fun add(timestamp: Long, type: EventType) {
        if (firstTimestamp == null) firstTimestamp = timestamp
        val previous = lastType
        if (previous != null) {
            val span = (timestamp - lastTimestamp).coerceAtLeast(0)
            if (previous == EventType.UNFOLD) {
                unfoldedMs += span
                if (type == EventType.FOLD) {
                    completedSessions++
                    completedSessionMs += span
                    longestUnfoldedMs = maxOf(longestUnfoldedMs, span)
                }
            } else {
                foldedMs += span
            }
        }
        lastType = type
        lastTimestamp = timestamp
    }

    fun finish(now: Long): Result {
        var folded = foldedMs
        var unfolded = unfoldedMs
        var longest = longestUnfoldedMs
        val ongoing = (now - lastTimestamp).coerceAtLeast(0)
        when (lastType) {
            EventType.UNFOLD -> {
                unfolded += ongoing
                longest = maxOf(longest, ongoing)
            }
            EventType.FOLD -> folded += ongoing
            null -> Unit
        }
        return Result(
            durations = StateDurations(folded, unfolded),
            longestUnfoldedMs = longest,
            avgUnfoldedSessionMs = if (completedSessions == 0) 0 else completedSessionMs / completedSessions,
            firstTimestamp = firstTimestamp,
        )
    }

    data class Result(
        val durations: StateDurations,
        val longestUnfoldedMs: Long,
        val avgUnfoldedSessionMs: Long,
        val firstTimestamp: Long?,
    )
}
