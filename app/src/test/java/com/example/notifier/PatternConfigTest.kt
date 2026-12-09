package com.example.notifier

import org.junit.Assert.*
import org.junit.Test

class PatternConfigTest {
    @Test fun selectedStrengthAppliesOnlyToPulsesAcrossRepeats() {
        for (strength in listOf(1, 128, 255)) {
            val config = PatternConfig.parse("0,400,100", 2, strength)
            assertArrayEquals(intArrayOf(0,strength,0,0,strength,0), config.amplitudes)
            assertArrayEquals(longArrayOf(0,400,100,0,400,100), config.timings)
        }
    }

    @Test fun systemStrengthAndInvalidValuesAreHandled() {
        assertArrayEquals(intArrayOf(0,-1), PatternConfig.parse("0,400", 1, 0).amplitudes)
        for (strength in listOf(-1, 256, Int.MAX_VALUE)) {
            assertThrows(IllegalArgumentException::class.java) { PatternConfig.parse("0,400", 1, strength) }
        }
    }

    @Test fun repeatsKeepPauseAndPulsePositionsForOddPatterns() {
        val config = PatternConfig.parse("0,400,100", 2)
        assertArrayEquals(longArrayOf(0,400,100,0,400,100), config.timings)
        assertArrayEquals(intArrayOf(0,-1,0,0,-1,0), config.amplitudes)
    }

    @Test fun defaultsHaveSixPulsesAndFiniteDuration() {
        val config = PatternConfig.parse(PatternConfig.DEFAULT_PATTERN, PatternConfig.DEFAULT_REPEATS)
        assertEquals(6, config.amplitudes.count { it == -1 })
        assertEquals(2800L, config.timings.sum())
    }

    @Test fun malformedAndUnboundedInputIsRejected() {
        for (value in listOf("", "400", "0,bad", "0,-1", "0,0", "0,10001", "0,400,", "999999999999999999999,1")) {
            assertThrows(IllegalArgumentException::class.java) { PatternConfig.parse(value, 1) }
        }
        for (count in listOf(-1, 0, 11, Int.MAX_VALUE)) {
            assertThrows(IllegalArgumentException::class.java) { PatternConfig.parse("0,400", count) }
        }
        assertThrows(IllegalArgumentException::class.java) { PatternConfig.parse("0,10000", 4) }
    }

    @Test fun notificationUpdatesDoNotReplayUnlessContentChanges() {
        val gate = NotificationGate()
        assertTrue(gate.changed("a", 1, false))
        assertFalse(gate.changed("a", 1, false))
        assertTrue(gate.changed("a", 2, false))
        assertFalse(gate.changed("a", 3, true))
        assertTrue(gate.changed("b", 3, true))
        gate.remove("a")
        assertTrue(gate.changed("a", 3, true))
    }

    @Test fun reconnectSeedsNotificationsWithoutReplayingThem() {
        val gate = NotificationGate()
        gate.changed("existing", 42, true)
        assertFalse(gate.changed("existing", 42, false))
        assertTrue(gate.changed("new", 42, false))
        gate.clear()
        assertTrue(gate.changed("existing", 42, false))
    }
}
