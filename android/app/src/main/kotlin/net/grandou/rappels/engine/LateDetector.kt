package net.grandou.rappels.engine

import kotlin.math.min

/**
 * The next reminder the engine expects to show: its instant [at] (epoch ms), the same instant on the monotonic
 * clock ([elapsedAt], ms since boot, sleep included) and the boot it belongs to.
 */
data class ExpectedReminder(val at: Long, val elapsedAt: Long, val bootCount: Int)

/** Tells whether the system let a reminder show up late (vendor battery management, typically). Pure. */
object LateDetector {
    /** Beyond this delay a reminder is reported. Deferrals of a few minutes happen in deep sleep. */
    const val THRESHOLD_MS = 15 * 60_000L

    /**
     * True if, now that the engine runs, [expected] is overdue by more than the threshold. Both clocks must say so:
     * a clock set forward only moves the wall clock, a clock set back only lets the monotonic one run ahead.
     * Nothing can be concluded after a reboot (the phone may have been off).
     */
    fun isLate(expected: ExpectedReminder, now: Long, elapsed: Long, bootCount: Int): Boolean =
        bootCount == expected.bootCount && min(now - expected.at, elapsed - expected.elapsedAt) > THRESHOLD_MS
}
