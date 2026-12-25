package com.codemew.foldercounter

import com.codemew.foldercounter.data.EventType
import com.codemew.foldercounter.data.EventType.FOLD
import com.codemew.foldercounter.data.EventType.UNFOLD
import com.codemew.foldercounter.tracking.FoldStateMachine
import com.codemew.foldercounter.tracking.FoldStateMachine.Transition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FoldStateMachineTest {

    /** Feeds one angle every [stepMs], then lets the last position settle, as the service's timer does. */
    private fun FoldStateMachine.feed(vararg angles: Float, stepMs: Long = 200, from: Long = 0): List<EventType> {
        var at = from
        val events = angles.toList().mapNotNull { angle -> onAngle(angle, at).also { at += stepMs } }
        return (events + listOfNotNull(settle(at + HELD))).map { it.type }
    }

    @Test
    fun firstReadingOnlySetsBaseline() {
        val machine = FoldStateMachine(initialFolded = null)
        assertEquals(emptyList<EventType>(), machine.feed(180f))
        assertEquals(false, machine.folded)
    }

    @Test
    fun fullCycleCountsOneFoldAndOneUnfold() {
        val machine = FoldStateMachine(initialFolded = null)
        // Closing, resting closed for a while (a still hinge sends nothing), then opening.
        val closing = machine.feed(180f, 150f, 90f, 40f, 10f, 2f, 0f)
        val opening = machine.feed(20f, 60f, 120f, 179f, from = 60_000)
        assertEquals(listOf(FOLD, UNFOLD), closing + opening)
    }

    @Test
    fun jitterInsideHysteresisBandIsIgnored() {
        val machine = FoldStateMachine(initialFolded = false)
        // Hovering between the thresholds must not produce any transition.
        val events = machine.feed(50f, 30f, 54f, 26f, 40f, 54.9f, 25.1f, stepMs = 2_000)
        assertEquals(emptyList<EventType>(), events)
        assertEquals(false, machine.folded)
    }

    @Test
    fun jitterAroundCloseThresholdCountsOnce() {
        val machine = FoldStateMachine(initialFolded = false)
        assertEquals(listOf(FOLD), machine.feed(24f, 26f, 24f, 27f, 23f, stepMs = 600))
    }

    @Test
    fun peekOpenCountsAsUnfoldThenFold() {
        val machine = FoldStateMachine(initialFolded = true)
        assertEquals(listOf(UNFOLD, FOLD), machine.feed(5f, 70f, 5f, stepMs = 1_500))
    }

    /** The bug behind a day with 750+ folds: each momentary wrong reading counted as a fold and an unfold. */
    @Test
    fun momentaryFalseReadingsAreNotCounted() {
        val open = FoldStateMachine(initialFolded = false)
        val closed = FoldStateMachine(initialFolded = true)
        repeat(750) { i ->
            val at = i * 60_000L
            assertNull(open.onAngle(0f, at))
            assertNull(open.onAngle(178f, at + 300))
            assertNull(closed.onAngle(180f, at))
            assertNull(closed.onAngle(0f, at + 900))
        }
        assertNull(open.settle(Long.MAX_VALUE))
        assertNull(closed.settle(Long.MAX_VALUE))
        assertEquals(false, open.folded)
        assertEquals(true, closed.folded)
    }

    @Test
    fun rapidFlickeringIsNotCountedHoweverLongItLasts() {
        val machine = FoldStateMachine(initialFolded = false)
        val flicker = FloatArray(1_000) { if (it % 2 == 0) 0f else 178f }
        assertEquals(emptyList<EventType>(), machine.feed(*flicker))
    }

    @Test
    fun realFoldDuringFlickeringIsCountedOnce() {
        val machine = FoldStateMachine(initialFolded = false)
        assertEquals(listOf(FOLD), machine.feed(0f, 178f, 0f, 178f, 0f))
        assertEquals(true, machine.folded)
    }

    @Test
    fun changeIsReportedWithTheTimeAndAngleItBeganWith() {
        val machine = FoldStateMachine(initialFolded = false)
        assertNull(machine.onAngle(20f, 5_000))
        assertNull(machine.onAngle(3f, 5_400))
        assertEquals(6_000L, machine.settlesAt)
        assertNull(machine.settle(5_999))
        assertEquals(Transition(FOLD, 5_000, 20f), machine.settle(6_000))
        assertNull(machine.settlesAt)
        assertNull(machine.settle(7_000))
    }

    @Test
    fun nextReadingConfirmsAChangeWhoseTimerNeverRan() {
        // The phone slept right after closing. Opening it hours later wakes it before the timer gets to run.
        val machine = FoldStateMachine(initialFolded = false)
        assertNull(machine.onAngle(0f, 1_000))
        assertEquals(Transition(FOLD, 1_000, 0f), machine.onAngle(90f, 9_000_000))
        assertEquals(Transition(UNFOLD, 9_000_000, 90f), machine.settle(9_001_000))
    }

    @Test
    fun impossibleAnglesAreIgnored() {
        val machine = FoldStateMachine(initialFolded = true)
        val events = machine.feed(Float.NaN, 720f, Float.POSITIVE_INFINITY, -90f, stepMs = 2_000)
        assertEquals(emptyList<EventType>(), events)
        assertEquals(true, machine.reading)
    }

    @Test
    fun changeWhileNotListeningIsCountedFromPersistedState() {
        // Was folded before a reboot, now open: the unfold really happened.
        val machine = FoldStateMachine(initialFolded = true)
        assertEquals(listOf(UNFOLD), machine.feed(175f))
    }

    @Test
    fun wrongFirstReadingAfterARestartIsNotCounted() {
        val machine = FoldStateMachine(initialFolded = false)
        assertEquals(emptyList<EventType>(), machine.feed(0f, 178f))
    }

    @Test
    fun unknownStateInBandPicksNearestSide() {
        assertEquals(true, FoldStateMachine(null).apply { onAngle(30f, 0) }.folded)
        assertEquals(false, FoldStateMachine(null).apply { onAngle(50f, 0) }.folded)
    }

    @Test
    fun classifiedStatesFromDisplayFallback() {
        val machine = FoldStateMachine(initialFolded = null)
        assertNull(machine.onFolded(true, 0))
        assertNull(machine.onFolded(true, 5_000))
        assertNull(machine.onFolded(false, 10_000))
        assertEquals(UNFOLD, machine.onFolded(true, 20_000)?.type)
        assertEquals(FOLD, machine.settle(21_000)?.type)
    }

    private companion object {
        const val HELD = 60_000L
    }
}
