package app.antiscroll.core.puzzle

import app.antiscroll.core.MonitoredApp
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PuzzleLockTest {
    private val lock = PuzzleLock(settleMs = 1_000)

    @Test fun `nothing is locked before a hardcore close`() {
        assertFalse(lock.shouldShowGame(0, MonitoredApp.INSTAGRAM, gameEnabled = true, hardcore = true))
    }

    @Test fun `after a close every monitored app shows the game`() {
        lock.onHardcoreClose(10_000, gameEnabled = true)
        assertTrue(lock.isLocked)
        MonitoredApp.entries.forEach {
            assertTrue(lock.shouldShowGame(20_000, it, gameEnabled = true, hardcore = true))
        }
        // Pas sur l'écran d'accueil ni dans une autre appli.
        assertFalse(lock.shouldShowGame(20_000, null, gameEnabled = true, hardcore = true))
    }

    @Test fun `the game waits for the closing gestures`() {
        lock.onHardcoreClose(10_000, gameEnabled = true)
        assertFalse(lock.shouldShowGame(10_500, MonitoredApp.YOUTUBE, gameEnabled = true, hardcore = true))
        assertTrue(lock.shouldShowGame(11_000, MonitoredApp.YOUTUBE, gameEnabled = true, hardcore = true))
    }

    @Test fun `a later close does not push the lock back`() {
        lock.onHardcoreClose(10_000, gameEnabled = true)
        lock.onHardcoreClose(10_900, gameEnabled = true)
        assertTrue(lock.shouldShowGame(11_000, MonitoredApp.YOUTUBE, gameEnabled = true, hardcore = true))
    }

    @Test fun `solving the series unlocks every app`() {
        lock.onHardcoreClose(0, gameEnabled = true)
        lock.unlock()
        assertFalse(lock.isLocked)
        assertFalse(lock.shouldShowGame(5_000, MonitoredApp.INSTAGRAM, gameEnabled = true, hardcore = true))
    }

    @Test fun `without the game option a close locks nothing`() {
        lock.onHardcoreClose(0, gameEnabled = false)
        assertFalse(lock.isLocked)
        assertFalse(lock.shouldShowGame(5_000, MonitoredApp.INSTAGRAM, gameEnabled = false, hardcore = true))
    }

    @Test fun `turning the game or hardcore off releases the lock`() {
        lock.onHardcoreClose(0, gameEnabled = true)
        assertFalse(lock.shouldShowGame(5_000, MonitoredApp.INSTAGRAM, gameEnabled = false, hardcore = true))
        assertFalse(lock.isLocked)
        lock.onHardcoreClose(0, gameEnabled = true)
        assertFalse(lock.shouldShowGame(5_000, MonitoredApp.INSTAGRAM, gameEnabled = true, hardcore = false))
        assertFalse(lock.isLocked)
    }
}
