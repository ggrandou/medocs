package net.grandou.rappels.engine

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LateDetectorTest {
    private val minute = 60_000L
    private val expected = ExpectedReminder(at = 1_000 * minute, elapsedAt = 100 * minute, bootCount = 3)

    /** [wall] and [mono] are the minutes elapsed past the expected instant on each clock. */
    private fun late(wall: Long, mono: Long = wall, boot: Int = 3) =
        LateDetector.isLate(expected, expected.at + wall * minute, expected.elapsedAt + mono * minute, boot)

    @Test fun onlyBeyondFifteenMinutes() {
        assertFalse(late(-30))
        assertFalse(late(0))
        assertFalse(late(15))
        assertTrue(late(16))
        assertTrue(late(600))
    }

    @Test fun clockChangesAreNotDelays() {
        assertFalse(late(wall = 120, mono = -60)) // set forward
        assertFalse(late(wall = 0, mono = 60)) // set back, the alarm waits for the wall-clock time
    }

    @Test fun nothingIsConcludedAfterAReboot() {
        assertFalse(late(wall = 120, mono = 120, boot = 4))
    }
}
