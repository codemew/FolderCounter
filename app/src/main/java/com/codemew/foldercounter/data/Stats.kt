package com.codemew.foldercounter.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

data class DayCount(val date: LocalDate, val folds: Int, val unfolds: Int)

/** What was recorded on one day. Only days with at least one fold or unfold have a record. */
data class DayRecord(
    val date: LocalDate,
    val folds: Int,
    val unfolds: Int,
    /** How many of these changes were undone in under [MIN_STATE_MS]: a sign of false hinge readings. */
    val brief: Int,
)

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
    /** Newest first, including the markers around deleted days. */
    val recent: List<HistoryEntry>,
    /** Every day with records, newest first. */
    val days: List<DayRecord> = emptyList(),
) {
    /** The change that led to the current state, or null if its record was deleted. */
    val lastEvent: FoldEvent? get() = recent.firstOrNull() as? FoldEvent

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
 * @param initial the state the device was in at [from] (that of the last entry before it), or null if unknown.
 * @param entries in chronological order; ones before [from] only update the starting state.
 */
fun timeInStates(initial: EventType?, entries: List<HistoryEntry>, from: Long, to: Long): StateDurations {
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

    for (entry in entries) {
        if (entry.timestamp < from) {
            state = entry.state
            continue
        }
        if (entry.timestamp >= to) break
        accrue(entry.timestamp)
        cursor = entry.timestamp
        state = entry.state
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
 * Takes the whole history, oldest first, one entry at a time (so it never has to be in memory),
 * and derives all-time durations and unfolded-session statistics.
 */
class SessionAccumulator {
    private var state: EventType? = null
    private var lastTimestamp = 0L

    /** Whether the current state began with a recorded event, rather than at the edge of a deleted day. */
    private var startKnown = false
    private var foldedMs = 0L
    private var unfoldedMs = 0L
    private var longestUnfoldedMs = 0L
    private var completedSessions = 0
    private var completedSessionMs = 0L
    private var firstTimestamp: Long? = null

    fun add(entry: HistoryEntry) {
        val isEvent = entry is FoldEvent
        if (isEvent && firstTimestamp == null) firstTimestamp = entry.timestamp
        val span = (entry.timestamp - lastTimestamp).coerceAtLeast(0)
        when (state) {
            EventType.UNFOLD -> {
                unfoldedMs += span
                if (entry.state != EventType.UNFOLD) {
                    longestUnfoldedMs = maxOf(longestUnfoldedMs, span)
                    // A session cut short by a deleted day has no known length, so it stays out of the average.
                    if (isEvent && startKnown) {
                        completedSessions++
                        completedSessionMs += span
                    }
                }
            }
            EventType.FOLD -> foldedMs += span
            null -> Unit
        }
        state = entry.state
        startKnown = isEvent
        lastTimestamp = entry.timestamp
    }

    fun finish(now: Long): Result {
        var folded = foldedMs
        var unfolded = unfoldedMs
        var longest = longestUnfoldedMs
        val ongoing = (now - lastTimestamp).coerceAtLeast(0)
        when (state) {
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

/** Takes the whole history, oldest first, one entry at a time, and sums it up per local day. */
class DayAccumulator(private val zone: ZoneId) {
    private class Day(var folds: Int = 0, var unfolds: Int = 0, var brief: Int = 0)

    private val days = LinkedHashMap<LocalDate, Day>()
    private val deletedDates = HashSet<LocalDate>()
    private var lastEvent: FoldEvent? = null
    private var lastEventDay: Day? = null

    // Entries come in order, so the date only has to be worked out when one falls outside the current day.
    private var date: LocalDate = LocalDate.MIN
    private var dayStart = 0L
    private var dayEnd = 0L

    fun add(entry: HistoryEntry) {
        val date = dateOf(entry.timestamp)
        if (entry !is FoldEvent) {
            if (entry is GapStart) deletedDates += date
            lastEvent = null
            return
        }
        val previous = lastEvent
        if (previous != null && previous.type != entry.type && entry.timestamp - previous.timestamp < MIN_STATE_MS) {
            lastEventDay?.let { it.brief++ }
        }
        val day = days.getOrPut(date) { Day() }
        when (entry.type) {
            EventType.FOLD -> day.folds++
            EventType.UNFOLD -> day.unfolds++
        }
        lastEvent = entry
        lastEventDay = day
    }

    private fun dateOf(timestamp: Long): LocalDate {
        if (timestamp !in dayStart until dayEnd) {
            date = Instant.ofEpochMilli(timestamp).atZone(zone).toLocalDate()
            dayStart = date.startMillis(zone)
            dayEnd = date.plusDays(1).startMillis(zone)
        }
        return date
    }

    fun newestFirst(): List<DayRecord> =
        days.map { (date, day) -> DayRecord(date, day.folds, day.unfolds, day.brief) }.asReversed()

    /** Days from the first record to [today], without those whose records were deleted. */
    fun daysTracked(today: LocalDate): Long {
        val first = days.keys.firstOrNull() ?: return 0
        val deleted = deletedDates.count { it > first && it <= today && it !in days }
        return ChronoUnit.DAYS.between(first, today) + 1 - deleted
    }
}
