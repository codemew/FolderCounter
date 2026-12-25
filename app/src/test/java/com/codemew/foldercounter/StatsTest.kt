package com.codemew.foldercounter

import com.codemew.foldercounter.data.DayAccumulator
import com.codemew.foldercounter.data.DayCount
import com.codemew.foldercounter.data.DayRecord
import com.codemew.foldercounter.data.EventType.FOLD
import com.codemew.foldercounter.data.EventType.UNFOLD
import com.codemew.foldercounter.data.FoldEvent
import com.codemew.foldercounter.data.GapEnd
import com.codemew.foldercounter.data.GapStart
import com.codemew.foldercounter.data.SessionAccumulator
import com.codemew.foldercounter.data.StateDurations
import com.codemew.foldercounter.data.dailyCounts
import com.codemew.foldercounter.data.hourlyCounts
import com.codemew.foldercounter.data.timeInStates
import com.codemew.foldercounter.ui.nextMilestone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class StatsTest {

    private val zone = ZoneOffset.UTC
    private val day = LocalDate.of(2026, 12, 5)
    private val midnight = day.atStartOfDay(zone).toInstant().toEpochMilli()
    private fun at(hour: Int, minute: Int = 0) = midnight + hour * HOUR + minute * MINUTE

    @Test
    fun timeInStatesSplitsAtEvents() {
        // Folded since yesterday, opened 08:00–09:30, folded again, opened at 12:00 until "now" (13:00).
        val events = listOf(
            FoldEvent(at(8), UNFOLD),
            FoldEvent(at(9, 30), FOLD),
            FoldEvent(at(12), UNFOLD),
        )
        val result = timeInStates(FOLD, events, from = midnight, to = at(13))
        assertEquals(StateDurations(foldedMs = 8 * HOUR + 150 * MINUTE, unfoldedMs = 90 * MINUTE + HOUR), result)
    }

    @Test
    fun timeInStatesWithUnknownStartIgnoresLeadingGap() {
        val events = listOf(FoldEvent(at(10), UNFOLD))
        val result = timeInStates(null, events, from = midnight, to = at(11))
        assertEquals(StateDurations(foldedMs = 0, unfoldedMs = HOUR), result)
    }

    @Test
    fun timeInStatesUsesEarlierEventsForStartingState() {
        val events = listOf(FoldEvent(midnight - HOUR, UNFOLD), FoldEvent(at(1), FOLD))
        val result = timeInStates(null, events, from = midnight, to = at(2))
        assertEquals(StateDurations(foldedMs = HOUR, unfoldedMs = HOUR), result)
    }

    @Test
    fun dailyCountsBucketsByLocalDate() {
        val events = listOf(
            FoldEvent(midnight - 30 * MINUTE, UNFOLD), // yesterday
            FoldEvent(at(9), FOLD),
            FoldEvent(at(10), UNFOLD),
            FoldEvent(at(23, 59), FOLD),
            FoldEvent(midnight - 9 * DAY, UNFOLD), // outside the window
        )
        val result = dailyCounts(events, day, 3, zone)
        assertEquals(
            listOf(
                DayCount(day.minusDays(2), 0, 0),
                DayCount(day.minusDays(1), 0, 1),
                DayCount(day, 2, 1),
            ),
            result,
        )
    }

    @Test
    fun hourlyCountsOnlyCountsRequestedType() {
        val events = listOf(FoldEvent(at(7, 5), UNFOLD), FoldEvent(at(7, 50), UNFOLD), FoldEvent(at(7, 55), FOLD))
        val hours = hourlyCounts(events, UNFOLD, zone)
        assertEquals(24, hours.size)
        assertEquals(2, hours[7])
        assertEquals(2, hours.sum())
    }

    @Test
    fun sessionAccumulatorTracksSessionsAndOngoingState() {
        val acc = SessionAccumulator()
        acc.add(FoldEvent(at(8), UNFOLD))
        acc.add(FoldEvent(at(8, 10), FOLD)) // 10 min session
        acc.add(FoldEvent(at(9), UNFOLD))
        acc.add(FoldEvent(at(9, 30), FOLD)) // 30 min session
        acc.add(FoldEvent(at(10), UNFOLD)) // ongoing
        val result = acc.finish(now = at(10, 45)) // ongoing 45 min becomes the longest

        assertEquals(at(8), result.firstTimestamp)
        assertEquals(StateDurations(foldedMs = 50 * MINUTE + 30 * MINUTE, unfoldedMs = 85 * MINUTE), result.durations)
        assertEquals(45 * MINUTE, result.longestUnfoldedMs)
        assertEquals(20 * MINUTE, result.avgUnfoldedSessionMs)
    }

    @Test
    fun sessionAccumulatorEmpty() {
        val result = SessionAccumulator().finish(now = at(12))
        assertNull(result.firstTimestamp)
        assertEquals(StateDurations(), result.durations)
        assertEquals(0, result.avgUnfoldedSessionMs)
    }

    @Test
    fun deletedDayCountsAsNoTimeInEitherState() {
        // Opened two days ago at 20:00. Yesterday was deleted; the phone was closed when it ended.
        val yesterday = midnight - DAY
        val history = listOf(
            FoldEvent(yesterday - 4 * HOUR, UNFOLD),
            GapStart(yesterday),
            GapEnd(midnight - 1, FOLD),
            FoldEvent(at(8), UNFOLD),
            FoldEvent(at(8, 20), FOLD),
        )
        val acc = SessionAccumulator().apply { history.forEach(::add) }
        val result = acc.finish(now = at(9))
        assertEquals(
            StateDurations(foldedMs = 8 * HOUR + 40 * MINUTE + 1, unfoldedMs = 4 * HOUR + 20 * MINUTE),
            result.durations,
        )
        assertEquals(4 * HOUR, result.longestUnfoldedMs)
        // The session cut off by the deleted day has no known length, so only the 20 minutes count.
        assertEquals(20 * MINUTE, result.avgUnfoldedSessionMs)

        assertEquals(
            StateDurations(foldedMs = 8 * HOUR + 40 * MINUTE, unfoldedMs = 20 * MINUTE),
            timeInStates(null, history, from = midnight, to = at(9)),
        )
    }

    @Test
    fun deletedTodayCountsTimeFromTheDeletionOn() {
        val history = listOf(FoldEvent(midnight - HOUR, FOLD), GapStart(midnight), GapEnd(at(10), UNFOLD))
        assertEquals(StateDurations(unfoldedMs = 2 * HOUR), timeInStates(null, history, from = midnight, to = at(12)))
    }

    @Test
    fun dayRecordsCountChangesAndSpotBriefOnes() {
        val days = DayAccumulator(zone)
        val yesterday = midnight - DAY
        days.add(FoldEvent(yesterday + HOUR, UNFOLD))
        repeat(750) { i ->
            days.add(FoldEvent(yesterday + 2 * HOUR + i * 5_000, FOLD))
            days.add(FoldEvent(yesterday + 2 * HOUR + i * 5_000 + 300, UNFOLD))
        }
        days.add(FoldEvent(at(9), FOLD))
        assertEquals(
            listOf(
                DayRecord(day, folds = 1, unfolds = 0, brief = 0),
                DayRecord(day.minusDays(1), folds = 750, unfolds = 751, brief = 750),
            ),
            days.newestFirst(),
        )
    }

    @Test
    fun deletedDaysDoNotLowerTheDailyAverage() {
        val days = DayAccumulator(zone)
        days.add(FoldEvent(midnight - 3 * DAY, UNFOLD))
        days.add(GapStart(midnight - 2 * DAY))
        days.add(GapEnd(midnight - DAY - 1, FOLD))
        assertEquals(3, days.daysTracked(day))

        // Today was deleted, then used again: it counts as a day once more.
        days.add(GapStart(midnight))
        days.add(GapEnd(at(10), FOLD))
        assertEquals(2, days.daysTracked(day))
        days.add(FoldEvent(at(11), UNFOLD))
        assertEquals(3, days.daysTracked(day))
        assertEquals(0, DayAccumulator(zone).daysTracked(day))
    }

    @Test
    fun milestones() {
        assertEquals(100, nextMilestone(0))
        assertEquals(250, nextMilestone(100))
        assertEquals(2_500, nextMilestone(1_284))
        assertEquals(200_000, nextMilestone(199_999))
        assertEquals(300_000, nextMilestone(200_000))
        assertEquals(400_000, nextMilestone(312_000))
    }

    private companion object {
        const val MINUTE = 60_000L
        const val HOUR = 60 * MINUTE
        const val DAY = 24 * HOUR
    }
}
