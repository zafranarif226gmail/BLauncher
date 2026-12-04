package com.movtery.zalithlauncher.game.fps

import org.junit.Assert.*
import org.junit.Test

class MeasuredFpsHistoryTest {
    @Test fun extremaAreOnlyFromVisibleSamples() {
        val history = MeasuredFpsHistory(3)
        listOf(900, 1, 60).forEach(history::record)
        assertEquals(900, history.maximum)
        assertEquals(1, history.minimum)
        history.record(45)
        assertEquals(listOf(1, 60, 45), history.samples)
        assertEquals(60, history.maximum) // 900 disappears immediately, no ten-second delay.
        history.record(50)
        assertEquals(45, history.minimum)
    }
    @Test fun unavailableIsNotFabricatedZeroAndClearsOldChart() {
        val history = MeasuredFpsHistory()
        history.record(60)
        history.record(-1)
        assertTrue(history.samples.isEmpty())
        history.record(0) // A measured stall really can be zero.
        assertEquals(listOf(0), history.samples)
        assertEquals(0, history.minimum)
        assertEquals(0, history.maximum)
        history.record(1234) // Never clamp measured FPS to the target's 900 maximum.
        assertEquals(1234, history.maximum)
        history.clear()
        assertTrue(history.samples.isEmpty())
    }
    @Test fun historyIsBoundedAndDoesNotInventWarmupSamples() {
        val history = MeasuredFpsHistory()
        assertTrue(history.samples.isEmpty())
        (1..30).forEach(history::record)
        assertEquals((16..30).toList(), history.samples)
    }
}
