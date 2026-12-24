package app.antiscroll.service

import android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK
import android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME
import android.view.accessibility.AccessibilityEvent
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.antiscroll.core.BlockReason
import app.antiscroll.core.MonitoredApp
import app.antiscroll.data.Settings
import app.antiscroll.service.ServiceHarness.Companion.INSTAGRAM
import app.antiscroll.service.ServiceHarness.Companion.YOUTUBE
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Comportement du service de bout en bout (écran simulé → gestes et écran de blocage).
 * Filet contre les régressions : ces cas doivent rester vrais quelle que soit la correction.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class AntiscrollServiceTest {
    private lateinit var h: ServiceHarness
    private val live get() = LiveStatus.live.value
    private val classic = Settings(sessionMinutes = 5, cooldownMinutes = 5)

    @After fun tearDown() { h.stop() }

    @Test fun `classic mode blocks after the session, with back then home then the block screen`() {
        h = ServiceHarness(classic)
        h.shorts()
        h.waitSeconds(4 * 60)
        assertTrue(h.gestures.isEmpty())
        h.waitSeconds(65)
        assertEquals(listOf(GLOBAL_ACTION_BACK, GLOBAL_ACTION_HOME), h.gestures)
        assertTrue(h.service.isBlockShowing)
        assertEquals(1, live.tracker.blocksToday)
        assertEquals(BlockReason.SESSION_LIMIT, live.tracker.blockCause)
    }

    @Test fun `the block screen goes away at the end of the pause and the app reopens`() {
        h = ServiceHarness(classic)
        h.shorts(); h.waitSeconds(5 * 60 + 3)
        h.home(); h.waitSeconds(5 * 60 + 2)
        assertFalse(h.service.isBlockShowing)
        assertNull(live.tracker.blockedUntilMs)
        val before = h.gestures.size
        h.shorts(); h.waitSeconds(60)
        assertEquals(before, h.gestures.size)
    }

    @Test fun `reopening shorts during the pause closes them again`() {
        h = ServiceHarness(classic)
        h.shorts(); h.waitSeconds(5 * 60 + 3)
        h.home(); h.service.leaveBlockScreen(); h.waitSeconds(5)
        val before = h.gestures.size
        h.shorts(); h.waitSeconds(2)
        assertEquals(before + 2, h.gestures.size)
        assertTrue(h.service.isBlockShowing)
    }

    @Test fun `normal videos and time outside the feed do not count`() {
        h = ServiceHarness(classic)
        h.youtube(); h.waitSeconds(10 * 60)
        assertEquals(0, live.tracker.todayMs)
        assertTrue(h.gestures.isEmpty())
    }

    @Test fun `time stops counting on the home screen and in other apps`() {
        h = ServiceHarness(classic)
        h.shorts(); h.waitSeconds(60)
        h.open("com.android.chrome", "url_bar")
        val counted = live.tracker.todayMs
        h.waitSeconds(60)
        assertEquals(counted, live.tracker.todayMs)
    }

    @Test fun `a disabled app is ignored`() {
        h = ServiceHarness(classic.copy(enabledApps = setOf(MonitoredApp.INSTAGRAM)))
        h.shorts(); h.waitSeconds(6 * 60)
        assertTrue(h.gestures.isEmpty())
    }

    @Test fun `counters survive a restart of the service`() {
        h = ServiceHarness(classic)
        h.shorts(); h.waitSeconds(120)
        h.home(); h.settle(); h.waitSeconds(31)
        h.restart()
        assertTrue(live.tracker.todayMs in 119_000L..120_000L)
    }

    @Test fun `hardcore closes the feed at once and leaves the rest open`() {
        h = ServiceHarness(classic.copy(hardcore = true))
        h.youtube(); h.waitSeconds(5)
        assertTrue(h.gestures.isEmpty())
        h.shorts(); h.pass(500)
        assertEquals(listOf(GLOBAL_ACTION_BACK, GLOBAL_ACTION_HOME), h.gestures)
        assertFalse(h.service.isBlockShowing)
    }

    @Test fun `hardcore lets a reel sent in a message play`() {
        h = ServiceHarness(classic.copy(hardcore = true))
        h.open(INSTAGRAM, "direct_thread_view"); h.waitSeconds(2)
        h.reels(); h.waitSeconds(10)
        assertTrue(h.gestures.isEmpty())
    }

    @Test fun `hardcore closes the reels tab opened from a screen with tabs`() {
        h = ServiceHarness(classic.copy(hardcore = true))
        h.open(INSTAGRAM, "tab_bar", "feed_tab"); h.waitSeconds(2)
        h.reels(); h.pass(500)
        assertTrue(h.blocked)
    }

    @Test fun `puzzle mode locks the app until the series is won`() {
        h = ServiceHarness(classic.copy(hardcore = true, puzzleGame = true))
        h.shorts(); h.waitSeconds(1)
        h.home(); h.waitSeconds(2)
        assertFalse(h.service.isPuzzleShowing)
        h.youtube()
        assertTrue(h.service.isPuzzleShowing)
        h.home()
        assertFalse(h.service.isPuzzleShowing)
    }

    @Test fun `content changes detect shorts without a window change`() {
        h = ServiceHarness(classic)
        h.youtube(); h.waitSeconds(2)
        h.screen(YOUTUBE, FakeView("reel_recycler"))
        h.event(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED, YOUTUBE)
        h.waitSeconds(10)
        assertTrue(live.tracker.todayMs in 9_000L..10_000L)
    }

    @Test fun `hidden views are ignored`() {
        h = ServiceHarness(classic)
        h.open(YOUTUBE, FakeView("reel_recycler", visible = false)); h.waitSeconds(10)
        assertEquals(0, live.tracker.todayMs)
        assertNotNull(h.service)
    }
}
