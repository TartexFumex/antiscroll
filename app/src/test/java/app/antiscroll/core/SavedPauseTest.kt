package app.antiscroll.core

import app.antiscroll.core.Limits.Companion.MINUTE
import app.antiscroll.core.Limits.Companion.SECOND
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** La pause survit à un redémarrage du service. */
class SavedPauseTest {
    private val day = 24 * 60 * MINUTE
    private val reels = Detection.ShortFeed(MonitoredApp.INSTAGRAM)
    private fun tracker() = SessionTracker { it / day }

    @Test fun `encoding round trips and rejects garbage`() {
        val p = SavedPause(1_766_570_000_000, BlockReason.DAILY_CAP)
        assertEquals(p, SavedPause.decode(SavedPause.encode(p)))
        listOf("", "12", "x|DAILY_CAP", "12|NOPE", "12|DAILY_CAP|3").forEach { assertNull(it, SavedPause.decode(it)) }
    }

    @Test fun `a restored pause blocks until its original end`() {
        val tr = tracker()
        tr.restorePause(SavedPause(5 * MINUTE, BlockReason.SESSION_LIMIT), MINUTE)
        assertTrue(tr.isPaused(MINUTE))
        assertEquals(Action.Block(5 * MINUTE, BlockReason.COOLDOWN, MonitoredApp.INSTAGRAM), tr.update(2 * MINUTE, reels))
        assertEquals(BlockReason.SESSION_LIMIT, tr.miniGameCause(2 * MINUTE))
        assertEquals(Action.None, tr.update(5 * MINUTE + SECOND, reels))
        assertFalse(tr.isPaused(5 * MINUTE + SECOND))
    }

    @Test fun `a finished pause or one far in the future is ignored`() {
        val tr = tracker()
        tr.restorePause(SavedPause(MINUTE, BlockReason.SESSION_LIMIT), 2 * MINUTE)
        assertNull(tr.state.blockedUntilMs)
        tr.restorePause(SavedPause(10 * day, BlockReason.SESSION_LIMIT), 2 * MINUTE)
        assertNull(tr.state.blockedUntilMs)
    }
}
