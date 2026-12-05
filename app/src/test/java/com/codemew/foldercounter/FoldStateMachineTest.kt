package com.codemew.foldercounter

import com.codemew.foldercounter.data.EventType
import com.codemew.foldercounter.tracking.FoldStateMachine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FoldStateMachineTest {

    private fun FoldStateMachine.feed(vararg angles: Float): List<EventType> = angles.toList().mapNotNull { onAngle(it) }

    @Test
    fun firstReadingOnlySetsBaseline() {
        val machine = FoldStateMachine(initialFolded = null)
        assertNull(machine.onAngle(180f))
        assertEquals(false, machine.folded)
    }

    @Test
    fun fullCycleCountsOneFoldAndOneUnfold() {
        val machine = FoldStateMachine(initialFolded = null)
        val events = machine.feed(180f, 150f, 90f, 40f, 10f, 2f, 0f, 20f, 60f, 120f, 179f)
        assertEquals(listOf(EventType.FOLD, EventType.UNFOLD), events)
    }

    @Test
    fun jitterInsideHysteresisBandIsIgnored() {
        val machine = FoldStateMachine(initialFolded = false)
        // Hovering between the thresholds must not produce any transition.
        val events = machine.feed(50f, 30f, 54f, 26f, 40f, 54.9f, 25.1f)
        assertEquals(emptyList<EventType>(), events)
        assertEquals(false, machine.folded)
    }

    @Test
    fun jitterAroundCloseThresholdCountsOnce() {
        val machine = FoldStateMachine(initialFolded = false)
        val events = machine.feed(24f, 26f, 24f, 27f, 23f)
        assertEquals(listOf(EventType.FOLD), events)
    }

    @Test
    fun peekOpenCountsAsUnfoldThenFold() {
        val machine = FoldStateMachine(initialFolded = true)
        val events = machine.feed(5f, 70f, 5f)
        assertEquals(listOf(EventType.UNFOLD, EventType.FOLD), events)
    }

    @Test
    fun changeWhileNotListeningIsCountedFromPersistedState() {
        // Was folded before a reboot, now open: the unfold really happened.
        val machine = FoldStateMachine(initialFolded = true)
        assertEquals(EventType.UNFOLD, machine.onAngle(175f))
    }

    @Test
    fun unknownStateInBandPicksNearestSide() {
        assertEquals(true, FoldStateMachine(null).apply { onAngle(30f) }.folded)
        assertEquals(false, FoldStateMachine(null).apply { onAngle(50f) }.folded)
    }

    @Test
    fun classifiedStatesFromDisplayFallback() {
        val machine = FoldStateMachine(initialFolded = null)
        assertNull(machine.onFolded(true))
        assertNull(machine.onFolded(true))
        assertEquals(EventType.UNFOLD, machine.onFolded(false))
        assertEquals(EventType.FOLD, machine.onFolded(true))
    }
}
