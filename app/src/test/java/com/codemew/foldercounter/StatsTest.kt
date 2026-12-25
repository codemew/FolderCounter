package com.codemew.foldercounter

import com.codemew.foldercounter.data.DashboardStats
import com.codemew.foldercounter.data.DayAccumulator
import com.codemew.foldercounter.data.DayCount
import com.codemew.foldercounter.data.DayRecord
import com.codemew.foldercounter.data.EventType.FOLD
import com.codemew.foldercounter.data.EventType.UNFOLD
import com.codemew.foldercounter.data.FoldEvent
import com.codemew.foldercounter.data.GapStart
import com.codemew.foldercounter.data.RecentAccumulator
import com.codemew.foldercounter.data.RecentEvent
import com.codemew.foldercounter.data.SessionAccumulator
import com.codemew.foldercounter.data.StateDurations
import com.codemew.foldercounter.data.StateMark
import com.codemew.foldercounter.data.Totals
import com.codemew.foldercounter.data.hourlyCounts
import com.codemew.foldercounter.data.lastDays
import com.codemew.foldercounter.data.timeInStates
import com.codemew.foldercounter.ui.brightestAt
import com.codemew.foldercounter.ui.nextMilestone
import com.codemew.foldercounter.ui.weeksOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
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
    fun dayRecordsBucketByLocalDate() {
        val days = DayAccumulator(zone)
        listOf(
            FoldEvent(midnight - 9 * DAY, UNFOLD),
            FoldEvent(midnight - 30 * MINUTE, UNFOLD), // yesterday
            FoldEvent(at(9), FOLD),
            FoldEvent(at(10), UNFOLD),
            FoldEvent(at(23, 59), FOLD),
        ).forEach(days::add)
        val records = days.newestFirst()
        assertEquals(listOf(day, day.minusDays(1), day.minusDays(9)), records.map { it.date })
        assertEquals(
            listOf(
                DayCount(day.minusDays(2), 0, 0),
                DayCount(day.minusDays(1), 0, 1),
                DayCount(day, 2, 1),
            ),
            lastDays(records, day, 3),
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

        assertEquals(StateDurations(foldedMs = 50 * MINUTE + 30 * MINUTE, unfoldedMs = 85 * MINUTE), result.durations)
        assertEquals(45 * MINUTE, result.longestUnfoldedMs)
        assertEquals(20 * MINUTE, result.avgUnfoldedSessionMs)
    }

    @Test
    fun sessionAccumulatorEmpty() {
        val result = SessionAccumulator().finish(now = at(12))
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
            StateMark(midnight - 1, FOLD),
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
        val history = listOf(FoldEvent(midnight - HOUR, FOLD), GapStart(midnight), StateMark(at(10), UNFOLD))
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
        days.add(StateMark(midnight - DAY - 1, FOLD))
        assertEquals(3, days.daysTracked(day))

        // Today was deleted, then used again: it counts as a day once more.
        days.add(GapStart(midnight))
        days.add(StateMark(at(10), FOLD))
        assertEquals(2, days.daysTracked(day))
        days.add(FoldEvent(at(11), UNFOLD))
        assertEquals(3, days.daysTracked(day))
        assertEquals(0, DayAccumulator(zone).daysTracked(day))
    }

    @Test
    fun numbersSetByHandReplaceTheDayAndLaterFoldsAddToThem() {
        val yesterday = day.minusDays(1)
        val lastWeek = day.minusDays(7)
        val days = DayAccumulator(
            zone,
            setByHand = mapOf(yesterday to Totals(10, 10), day to Totals(3, 4), lastWeek to Totals(0, 0)),
        )
        // Yesterday's events were turned into marks. Today was set at noon and the phone was closed once since then.
        days.add(StateMark(midnight - 5 * HOUR, UNFOLD))
        days.add(StateMark(midnight - 4 * HOUR, FOLD))
        days.add(StateMark(at(9), UNFOLD))
        days.add(FoldEvent(at(13), FOLD))
        assertEquals(
            listOf(
                DayRecord(day, folds = 4, unfolds = 4, setByHand = true),
                DayRecord(yesterday, folds = 10, unfolds = 10, setByHand = true),
                DayRecord(lastWeek, folds = 0, unfolds = 0, setByHand = true),
            ),
            days.newestFirst(),
        )
        assertEquals(8, days.daysTracked(day))
    }

    @Test
    fun timesOfADaySetByHandStillCountAsTime() {
        val marks = listOf(StateMark(at(8), UNFOLD), StateMark(at(9), FOLD), FoldEvent(at(12), UNFOLD))
        assertEquals(
            StateDurations(foldedMs = 3 * HOUR, unfoldedMs = 2 * HOUR),
            timeInStates(null, marks, from = midnight, to = at(13)),
        )
    }

    @Test
    fun recentEventsLeaveOutMarksAndUnknownSpans() {
        val recent = RecentAccumulator(limit = 2)
        recent.add(FoldEvent(at(7), UNFOLD))
        recent.add(FoldEvent(at(8), FOLD))
        recent.add(StateMark(at(9), UNFOLD))
        recent.add(FoldEvent(at(10), FOLD))
        assertEquals(
            listOf(RecentEvent(FoldEvent(at(10), FOLD), null), RecentEvent(FoldEvent(at(8), FOLD), HOUR)),
            recent.newestFirst(),
        )
        assertEquals(FoldEvent(at(10), FOLD), recent.lastEntry)
    }

    @Test
    fun busiestDayIsTheLatestOfEquals() {
        val days = listOf(5, 9, 9, 2).mapIndexed { i, n -> DayRecord(day.minusDays(i.toLong()), folds = n, unfolds = n) }
        assertEquals(day.minusDays(1), DashboardStats.empty(day).copy(days = days).peakDay?.date)
        assertNull(DashboardStats.empty(day).peakDay)
    }

    @Test
    fun calendarWeeksAlignWithTheFirstDayOfTheWeek() {
        // 1 December 2026 is a Tuesday.
        val monday = weeksOf(YearMonth.of(2026, 12), DayOfWeek.MONDAY)
        assertEquals(listOf(null, 1, 2, 3, 4, 5, 6), monday.first().map { it?.dayOfMonth })
        assertEquals(listOf(28, 29, 30, 31, null, null, null), monday.last().map { it?.dayOfMonth })
        val sunday = weeksOf(YearMonth.of(2026, 12), DayOfWeek.SUNDAY)
        assertEquals(listOf(null, null, 1, 2, 3, 4, 5), sunday.first().map { it?.dayOfMonth })
        // February 2027 fills exactly four weeks starting on Monday.
        assertEquals(4, weeksOf(YearMonth.of(2027, 2), DayOfWeek.MONDAY).size)
        assertEquals((1..28).toList(), weeksOf(YearMonth.of(2027, 2), DayOfWeek.MONDAY).flatten().map { it?.dayOfMonth })
    }

    @Test
    fun oneExtremeDayDoesNotDimTheRestOfTheMonth() {
        assertEquals(52, brightestAt(listOf(22, 37, 40, 52)))
        assertEquals(76, brightestAt(listOf(28, 34, 38, 46, 752)))
        assertEquals(752, brightestAt(listOf(752)))
        assertEquals(1, brightestAt(emptyList()))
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
