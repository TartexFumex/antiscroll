package app.antiscroll.data

import app.antiscroll.core.Limits.Companion.MINUTE
import app.antiscroll.core.MonitoredApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsTest {
    @Test fun `defaults match the validated brief`() {
        val s = Settings()
        assertEquals(setOf(MonitoredApp.YOUTUBE, MonitoredApp.INSTAGRAM), s.enabledApps)
        val l = s.toLimits()
        assertEquals(20 * MINUTE, l.sessionMaxMs)
        assertEquals(5 * MINUTE, l.cooldownMs)
        assertNull(l.dailyCapMs)
    }

    @Test fun `settings map to limits`() {
        val l = Settings(sessionMinutes = 10, cooldownMinutes = 15, dailyCapMinutes = 60, warnEnabled = false).toLimits()
        assertEquals(10 * MINUTE, l.sessionMaxMs)
        assertEquals(15 * MINUTE, l.cooldownMs)
        assertEquals(60 * MINUTE, l.dailyCapMs)
        assertFalse(l.warnEnabled)
    }

    @Test fun `hardcore is off by default and maps to limits`() {
        assertFalse(Settings().toLimits().hardcore)
        assertTrue(Settings(hardcore = true).toLimits().hardcore)
    }

    @Test fun `feed scroll budget defaults to two minutes`() {
        assertEquals(2 * MINUTE, Settings().toLimits().feedScrollBudgetMs)
        assertEquals(5 * MINUTE, Settings(feedScrollSeconds = 300).toLimits().feedScrollBudgetMs)
        assertEquals(30_000L, Settings(feedScrollSeconds = 30).toLimits().feedScrollBudgetMs)
    }

    @Test fun `game mode is off by default`() {
        assertFalse(Settings().puzzleGame)
    }

    @Test fun `game level is easy by default`() {
        assertEquals(app.antiscroll.core.puzzle.Difficulty.EASY, Settings().puzzleDifficulty)
    }

    @Test fun `games tab level is easy by default`() {
        assertEquals(app.antiscroll.core.puzzle.Difficulty.EASY, Settings().freePlayDifficulty)
    }
}
