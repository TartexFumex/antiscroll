package app.antiscroll.service

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.antiscroll.core.MonitoredApp
import app.antiscroll.data.Settings
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Une pause ne se lève ni par les réglages, ni par un redémarrage du service. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class PauseBypassTest {
    private lateinit var h: ServiceHarness

    @After fun tearDown() { h.stop() }

    private fun paused() {
        h = ServiceHarness(Settings(sessionMinutes = 5, cooldownMinutes = 5))
        h.shorts(); h.waitSeconds(5 * 60 + 3)
        h.home(); h.service.leaveBlockScreen(); h.waitSeconds(5)
    }

    private fun assertShortsClosed() {
        val before = h.gestures.size
        h.shorts(); h.waitSeconds(2)
        assertEquals(before + 2, h.gestures.size)
        assertTrue(h.service.isBlockShowing)
    }

    private fun assertShortsOpen() {
        h.home(); h.waitSeconds(5)
        val before = h.gestures.size
        h.shorts(); h.waitSeconds(30)
        assertEquals(before, h.gestures.size)
    }

    @Test fun `unticking the app waits for the end of the pause`() {
        paused()
        h.change { it.copy(enabledApps = setOf(MonitoredApp.INSTAGRAM)) }
        assertShortsClosed()
        h.home(); h.waitSeconds(5 * 60)
        assertShortsOpen()
        h.waitSeconds(6 * 60) // décochée : plus jamais bloquée
        assertTrue(!h.service.isBlockShowing)
    }

    @Test fun `switching hardcore on and off does not lift the pause`() {
        paused()
        h.change { it.copy(hardcore = true) }
        h.youtube(); h.waitSeconds(3)
        h.home(); h.service.leaveBlockScreen(); h.waitSeconds(3)
        h.change { it.copy(hardcore = false) }
        assertShortsClosed()
    }

    @Test fun `hardcore chosen during a pause starts when it ends`() {
        paused()
        h.change { it.copy(hardcore = true) }
        h.waitSeconds(5 * 60)
        val before = h.gestures.size
        h.shorts(); h.pass(500)
        assertEquals(before + 2, h.gestures.size)
        assertTrue(!h.service.isBlockShowing)
    }

    @Test fun `the pause survives a restart of the service`() {
        paused()
        h.restart()
        assertShortsClosed()
        h.home(); h.waitSeconds(5 * 60)
        assertShortsOpen()
    }

    @Test fun `ticking one more app during a pause applies at once`() {
        paused()
        h.change { it.copy(enabledApps = it.enabledApps + MonitoredApp.TIKTOK) }
        val before = h.gestures.size
        h.open("com.zhiliaoapp.musically", "main"); h.waitSeconds(2)
        assertEquals(before + 2, h.gestures.size)
    }
}
