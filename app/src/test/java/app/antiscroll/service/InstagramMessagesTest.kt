package app.antiscroll.service

import android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK
import android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME
import android.view.accessibility.AccessibilityEvent
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.antiscroll.data.Settings
import app.antiscroll.service.ServiceHarness.Companion.INSTAGRAM
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Pause ou plafond : Instagram s'ouvre sur les messages ; tout onglet hors messages et profil le ferme. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class InstagramMessagesTest {
    private lateinit var h: ServiceHarness
    private val app = ApplicationProvider.getApplicationContext<android.app.Application>()

    @After fun tearDown() { h.stop() }

    private fun paused(settings: Settings = Settings(sessionMinutes = 5, cooldownMinutes = 30)) {
        h = ServiceHarness(settings)
        h.shorts(); h.waitSeconds(minOf(settings.sessionMinutes, settings.dailyCapMinutes.takeIf { it > 0 } ?: 99) * 60 + 3)
        assertTrue(h.service.isBlockShowing)
        h.home(); h.service.leaveBlockScreen(); h.waitSeconds(5)
    }

    private fun tabs(selected: String, vararg more: String): Array<FakeView> =
        (listOf("feed_tab", "clips_tab", "direct_tab", "search_tab", "profile_tab").map { FakeView(it, selected = it == selected) } +
            more.map { FakeView(it) }).toTypedArray()

    private fun openMessages() {
        h.open(INSTAGRAM, *tabs("feed_tab"))
        val intent = shadowOf(app).nextStartedActivity
        assertEquals("https://www.instagram.com/direct/inbox/", intent.dataString)
        assertEquals(INSTAGRAM, intent.`package`)
        h.waitSeconds(1)
        h.open(INSTAGRAM, *tabs("direct_tab", "direct_inbox_action_bar"))
    }

    private fun assertUsable(seconds: Int = 60) {
        val before = h.gestures.size
        h.waitSeconds(seconds)
        assertEquals(before, h.gestures.size)
        assertFalse(h.service.isBlockShowing)
    }

    @Test fun `messages, conversation and profile stay usable during a pause`() {
        paused()
        openMessages(); assertUsable()
        h.open(INSTAGRAM, "direct_thread_header", "row_thread_composer_edittext"); assertUsable()
        h.open(INSTAGRAM, *tabs("profile_tab", "profile_viewpager")); assertUsable()
        assertNull(shadowOf(app).nextStartedActivity)
    }

    @Test fun `each other tab closes instagram and shows the block screen`() {
        paused()
        for (tab in listOf("feed_tab", "clips_tab", "search_tab")) {
            openMessages(); assertUsable(5)
            val before = h.gestures.size
            h.open(INSTAGRAM, *tabs(tab)); h.waitSeconds(1)
            assertEquals(tab, listOf(GLOBAL_ACTION_BACK, GLOBAL_ACTION_HOME), h.gestures.drop(before))
            assertTrue(tab, h.service.isBlockShowing)
            h.home(); h.service.leaveBlockScreen(); h.waitSeconds(5)
        }
    }

    @Test fun `a tab change that sends no event is still seen`() {
        paused()
        openMessages(); h.waitSeconds(3)
        h.screen(INSTAGRAM, *tabs("feed_tab"))
        h.waitSeconds(2)
        assertTrue(h.service.isBlockShowing)
    }

    @Test fun `a reel sent in a message plays, the next one closes`() {
        paused()
        openMessages()
        h.open(INSTAGRAM, "direct_thread_header"); h.waitSeconds(3)
        h.reels(); assertUsable(20)
        h.event(AccessibilityEvent.TYPE_VIEW_SCROLLED, INSTAGRAM) { fromIndex = 0 }
        assertFalse(h.service.isBlockShowing)
        h.event(AccessibilityEvent.TYPE_VIEW_SCROLLED, INSTAGRAM) { fromIndex = 1 }
        h.waitSeconds(1)
        assertTrue(h.service.isBlockShowing)
    }

    @Test fun `works at the daily cap too`() {
        paused(Settings(sessionMinutes = 60, dailyCapMinutes = 15))
        openMessages(); assertUsable()
        h.open(INSTAGRAM, *tabs("clips_tab")); h.waitSeconds(1)
        assertTrue(h.service.isBlockShowing)
    }

    @Test fun `unknown instagram screens end up blocked`() {
        paused()
        h.open(INSTAGRAM, "renamed"); h.waitSeconds(15)
        assertTrue(h.service.isBlockShowing)
    }

    @Test fun `at the end of the pause every tab opens again`() {
        paused(Settings(sessionMinutes = 5, cooldownMinutes = 5))
        openMessages(); h.waitSeconds(5 * 60)
        h.open(INSTAGRAM, *tabs("feed_tab")); assertUsable()
    }

    @Test fun `outside a pause instagram opens where it wants`() {
        h = ServiceHarness(Settings())
        h.open(INSTAGRAM, *tabs("feed_tab")); assertUsable()
        assertNull(shadowOf(app).nextStartedActivity)
    }

    @Test fun `hardcore still closes the reels tab opened from the inbox`() {
        h = ServiceHarness(Settings(hardcore = true))
        h.open(INSTAGRAM, *tabs("direct_tab", "direct_inbox_action_bar")); h.waitSeconds(3)
        h.reels(); h.pass(500)
        assertTrue(h.blocked)
    }
}
