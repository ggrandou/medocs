package net.grandou.rappels.reminders

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import net.grandou.rappels.engine.ExpectedReminder
import net.grandou.rappels.engine.LateDetector

/** A reminder planned at [plannedAt] that the app could only show at [shownAt] (epoch ms). */
data class LateReminder(val plannedAt: Long, val shownAt: Long)

/**
 * Remembers the next expected reminder and the last one that came late, until the user closes the warning or
 * grants the battery exemption; the user can also ask to ignore delays. Detection rules in [LateDetector].
 */
object LateReminders {
    private const val PREFS = "late"
    private const val KEY_EXPECTED_AT = "expected_at"
    private const val KEY_EXPECTED_ELAPSED = "expected_elapsed"
    private const val KEY_EXPECTED_BOOT = "expected_boot"
    private const val KEY_PLANNED = "late_planned"
    private const val KEY_SHOWN = "late_shown"

    private const val KEY_IGNORED = "ignored"

    private val state = MutableStateFlow<LateReminder?>(null)
    private val ignoredState = MutableStateFlow(false)

    private fun prefs(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private fun bootCount(c: Context) = Settings.Global.getInt(c.contentResolver, Settings.Global.BOOT_COUNT, 0)

    /** The warning to show, if any. */
    fun observe(context: Context): StateFlow<LateReminder?> {
        state.value = read(context)
        return state
    }

    /** Whether the user asked not to be told about late reminders. */
    fun observeIgnored(context: Context): StateFlow<Boolean> {
        ignoredState.value = prefs(context).getBoolean(KEY_IGNORED, false)
        return ignoredState
    }

    /** Ignoring also closes the current warning; delays met meanwhile are not kept for later. */
    fun setIgnored(c: Context, ignored: Boolean) {
        prefs(c).edit().putBoolean(KEY_IGNORED, ignored).apply()
        ignoredState.value = ignored
        if (ignored) dismiss(c)
    }

    private fun read(c: Context): LateReminder? {
        val p = prefs(c)
        return if (p.contains(KEY_PLANNED)) LateReminder(p.getLong(KEY_PLANNED, 0), p.getLong(KEY_SHOWN, 0)) else null
    }

    /** To call when the engine starts running: was the expected reminder due long ago? */
    fun check(c: Context) {
        val p = prefs(c)
        if (p.getBoolean(KEY_IGNORED, false) || !p.contains(KEY_EXPECTED_AT)) return
        val expected = ExpectedReminder(p.getLong(KEY_EXPECTED_AT, 0), p.getLong(KEY_EXPECTED_ELAPSED, 0), p.getInt(KEY_EXPECTED_BOOT, 0))
        val now = System.currentTimeMillis()
        if (LateDetector.isLate(expected, now, SystemClock.elapsedRealtime(), bootCount(c))) {
            p.edit().putLong(KEY_PLANNED, expected.at).putLong(KEY_SHOWN, now).apply()
            state.value = read(c)
        }
    }

    /** Sets the reminder to watch; null when there is none, or when its delay would have another explanation. */
    fun expect(c: Context, at: Long?) {
        val e = prefs(c).edit()
        if (at == null) {
            e.remove(KEY_EXPECTED_AT)
        } else {
            e.putLong(KEY_EXPECTED_AT, at)
                .putLong(KEY_EXPECTED_ELAPSED, SystemClock.elapsedRealtime() + (at - System.currentTimeMillis()))
                .putInt(KEY_EXPECTED_BOOT, bootCount(c))
        }
        e.apply()
    }

    /** Closes the warning (until another reminder comes late). */
    fun dismiss(c: Context) {
        prefs(c).edit().remove(KEY_PLANNED).remove(KEY_SHOWN).apply()
        state.value = null
    }
}
