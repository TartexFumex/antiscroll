package app.antiscroll.service

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.antiscroll.data.Settings
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Plafond du jour : le flux est fermé jusqu'à minuit, le reste de l'appli reste ouvert. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class DailyCapTest {
    private lateinit var h: ServiceHarness
    private val live get() = LiveStatus.live.value

    @After fun tearDown() { h.stop() }

    private fun capReached() {
        h = ServiceHarness(Settings(sessionMinutes = 60, cooldownMinutes = 5, dailyCapMinutes = 15))
        h.shorts(); h.waitSeconds(15 * 60 + 3)
        assertTrue(h.service.isBlockShowing)
        h.home()
    }

    @Test fun `shorts stay closed long after the old five minutes and count as one block`() {
        capReached()
        h.service.leaveBlockScreen(); h.waitSeconds(30 * 60)
        val before = h.gestures.size
        h.shorts(); h.waitSeconds(2)
        assertEquals(before + 2, h.gestures.size)
        assertTrue(h.service.isBlockShowing)
        assertEquals(1, live.tracker.blocksToday)
    }

    @Test fun `normal youtube videos stay available`() {
        capReached()
        h.service.leaveBlockScreen(); h.waitSeconds(5)
        val before = h.gestures.size
        h.youtube(); h.waitSeconds(60)
        assertEquals(before, h.gestures.size)
        assertFalse(h.service.isBlockShowing)
    }

    @Test fun `the screen leaves by itself after the pause duration but the block stays`() {
        capReached()
        h.waitSeconds(4 * 60)
        assertTrue(h.service.isBlockShowing)
        h.waitSeconds(65)
        assertFalse(h.service.isBlockShowing)
        h.shorts(); h.waitSeconds(2)
        assertTrue(h.service.isBlockShowing)
    }

    @Test fun `the block survives a restart and ends at midnight`() {
        capReached()
        h.service.leaveBlockScreen(); h.settle(); h.restart()
        h.shorts(); h.waitSeconds(2)
        assertTrue(h.service.isBlockShowing)
        h.home(); h.service.leaveBlockScreen()
        h.pass(14 * 3_600_000L)
        val before = h.gestures.size
        h.shorts(); h.waitSeconds(30)
        assertEquals(before, h.gestures.size)
        assertTrue(live.tracker.todayMs in 28_000L..30_000L)
    }
}
