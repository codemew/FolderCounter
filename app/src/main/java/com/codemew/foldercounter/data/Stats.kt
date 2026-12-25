package com.codemew.foldercounter.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

data class DayCount(val date: LocalDate, val folds: Int, val unfolds: Int)

/** The numbers of one day. Only days with at least one fold or unfold, or with numbers set by hand, have a record. */
data class DayRecord(
    val date: LocalDate,
    val folds: Int,
    val unfolds: Int,
    /** How many of these changes were undone in under [MIN_STATE_MS]: a sign of false hinge readings. */
    val brief: Int = 0,
    /** Whether the numbers were set by hand (for today, folds made since then are added). */
    val setByHand: Boolean = false,
) {
    /** The higher of the two counts: how busy the day was. */
    val peak: Int get() = maxOf(folds, unfolds)
}

data class StateDurations(val foldedMs: Long = 0, val unfoldedMs: Long = 0) {
    val totalMs: Long get() = foldedMs + unfoldedMs
}

/** A counted event, and how long the state before it lasted (null if its start isn't known). */
data class RecentEvent(val event: FoldEvent, val previousStateMs: Long?)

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
    val longestUnfoldedMs: Long,
    val avgUnfoldedSessionMs: Long,
    val mostActiveHour: Int?,
    /** Newest first. */
    val recent: List<RecentEvent>,
    /** The change that led to the current state, or null if its record was deleted or replaced. */
    val lastEvent: FoldEvent?,
    /** Every day with records, newest first. */
    val days: List<DayRecord>,
) {
    /** The day with the most unfolds; the latest one if there are several. */
    val peakDay: DayRecord? = days.maxByOrNull { it.unfolds }?.takeIf { it.unfolds > 0 }

    val trackingSince: LocalDate? get() = days.lastOrNull()?.date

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
            lastSevenDays = lastDays(emptyList(), today, 7),
            avgUnfoldsPerDay = 0.0,
            longestUnfoldedMs = 0,
            avgUnfoldedSessionMs = 0,
            mostActiveHour = null,
            recent = emptyList(),
            lastEvent = null,
            days = emptyList(),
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

/** Counts for the [count] days ending on [endDate] (inclusive), oldest first. Days without a record count as zero. */
fun lastDays(records: List<DayRecord>, endDate: LocalDate, count: Int): List<DayCount> {
    val byDate = records.associateBy { it.date }
    return (count - 1L downTo 0L).map { back ->
        val date = endDate.minusDays(back)
        DayCount(date, byDate[date]?.folds ?: 0, byDate[date]?.unfolds ?: 0)
    }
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

    /** Whether the current state began with a counted event, rather than on a deleted day or one set by hand. */
    private var startKnown = false
    private var foldedMs = 0L
    private var unfoldedMs = 0L
    private var longestUnfoldedMs = 0L
    private var completedSessions = 0
    private var completedSessionMs = 0L

    fun add(entry: HistoryEntry) {
        val isEvent = entry is FoldEvent
        val span = (entry.timestamp - lastTimestamp).coerceAtLeast(0)
        when (state) {
            EventType.UNFOLD -> {
                unfoldedMs += span
                if (entry.state != EventType.UNFOLD) {
                    longestUnfoldedMs = maxOf(longestUnfoldedMs, span)
                    // A session that began or ended with something other than a counted event stays out of the average.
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
        )
    }

    data class Result(
        val durations: StateDurations,
        val longestUnfoldedMs: Long,
        val avgUnfoldedSessionMs: Long,
    )
}

/** Takes the whole history, oldest first, one entry at a time, and keeps the last [limit] counted events. */
class RecentAccumulator(private val limit: Int) {
    private val events = ArrayDeque<RecentEvent>()

    var lastEntry: HistoryEntry? = null
        private set

    fun add(entry: HistoryEntry) {
        if (entry is FoldEvent) {
            if (events.size == limit) events.removeFirst()
            events += RecentEvent(entry, (lastEntry as? FoldEvent)?.let { entry.timestamp - it.timestamp })
        }
        lastEntry = entry
    }

    fun newestFirst(): List<RecentEvent> = events.asReversed().toList()
}

/**
 * Takes the whole history, oldest first, one entry at a time, and sums it up per local day.
 *
 * @param setByHand numbers entered for a day. They add to the events still counted on it.
 */
class DayAccumulator(private val zone: ZoneId, private val setByHand: Map<LocalDate, Totals> = emptyMap()) {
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

    fun newestFirst(): List<DayRecord> = (days.keys + setByHand.keys).sortedDescending().map { date ->
        val day = days[date]
        val extra = setByHand[date]
        DayRecord(
            date = date,
            folds = (day?.folds ?: 0) + (extra?.folds ?: 0),
            unfolds = (day?.unfolds ?: 0) + (extra?.unfolds ?: 0),
            brief = day?.brief ?: 0,
            setByHand = extra != null,
        )
    }

    /** Days from the first record to [today], without those whose records were deleted. */
    fun daysTracked(today: LocalDate): Long {
        val recorded = days.keys + setByHand.keys
        val first = recorded.minOrNull() ?: return 0
        val deleted = deletedDates.count { it > first && it <= today && it !in recorded }
        return ChronoUnit.DAYS.between(first, today) + 1 - deleted
    }
}
