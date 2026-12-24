package app.antiscroll.core

import app.antiscroll.core.PauseGate.Place
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Instagram pendant une pause : messages et profil seulement. */
class PauseGateTest {
    private val ig = "com.instagram.android"
    private val other = Detection.OtherScreen(MonitoredApp.INSTAGRAM)
    private val tabs = listOf("feed_tab", "clips_tab", "direct_tab", "search_tab", "profile_tab")

    private fun snap(vararg ids: String, selected: String? = null) = ScreenSnapshot(
        ig, ids.map { "$ig:id/$it" }.toSet(), selectedIds = setOfNotNull(selected?.let { "$ig:id/$it" }),
    )
    private fun tab(selected: String?, vararg ids: String) = snap(*(tabs + ids).toTypedArray(), selected = selected)

    private val home = ScreenSnapshot("com.sec.android.app.launcher")
    private val inbox = tab("direct_tab", "direct_inbox_action_bar")
    private val thread = snap("direct_thread_header", "row_thread_composer_edittext")
    private val feed = tab("feed_tab")
    private val profile = tab("profile_tab", "profile_viewpager")

    private fun PauseGate.see(s: ScreenSnapshot, t: Long, d: Detection = if (s.packageName == ig) other else Detection.Ignored) =
        apply(s, d, t, paused = true)

    private fun inside() = PauseGate(links = 3).also { it.see(home, 0); it.see(inbox, 1_000) }

    @Test fun `screens are recognised`() {
        val g = PauseGate()
        assertEquals(Place.MESSAGES, g.place(inbox, other))
        assertEquals(Place.MESSAGES, g.place(tab(null, "direct_inbox_action_bar"), other))
        assertEquals(Place.MESSAGES, g.place(thread, other))
        assertEquals(Place.PROFILE, g.place(profile, other))
        listOf("feed_tab", "clips_tab", "search_tab").forEach { assertEquals(Place.FORBIDDEN, g.place(tab(it), other)) }
        assertEquals(Place.UNCLEAR, g.place(tab(null), other))
        assertEquals(Place.UNKNOWN, g.place(snap("camera"), other))
        assertEquals(Place.FORBIDDEN, g.place(snap("clips_viewer_view_pager"), Detection.ShortFeed(MonitoredApp.INSTAGRAM)))
        assertEquals(Place.UNKNOWN, g.place(snap("clips_viewer_view_pager"), Detection.ShortFeed(MonitoredApp.INSTAGRAM, shared = true)))
    }

    @Test fun `opening on the feed goes to the messages once`() {
        val g = PauseGate(links = 3)
        g.see(home, 0)
        assertEquals(PauseGate.Result(true, 0), g.see(feed, 1_000))
        assertEquals(PauseGate.Result(true), g.see(feed, 2_000))
        assertEquals(PauseGate.Result(true), g.see(inbox, 3_000))
        assertEquals(PauseGate.Result(true), g.see(thread, 60_000))
        assertEquals(PauseGate.Result(true), g.see(inbox, 90_000))
    }

    @Test fun `opening on a conversation stays there`() {
        val g = PauseGate(links = 3)
        g.see(home, 0)
        assertNull(g.see(snap(), 1_000).openInbox)
        assertEquals(PauseGate.Result(true), g.see(thread, 2_000))
    }

    @Test fun `other tabs close, profile does not`() {
        listOf("feed_tab", "clips_tab", "search_tab").forEach { t ->
            val g = inside()
            assertTrue(g.see(profile, 5_000).exempt)
            assertFalse(t, g.see(tab(t), 6_000).exempt)
            // Fermé tant qu'on n'a pas quitté l'appli, même si l'écran change.
            assertFalse(g.see(inbox, 7_000).exempt)
            // Rouvrir renvoie aux messages.
            g.see(home, 7_100)
            assertEquals(0, g.see(feed, 7_500).openInbox)
        }
    }

    @Test fun `if the messages are never recognised everything is blocked`() {
        val g = PauseGate(links = 3)
        val opened = mutableListOf<Int>()
        var t = 1_000L
        var last = PauseGate.Result(true)
        while (t < 15_000) { last = g.see(snap("renamed"), t).also { r -> r.openInbox?.let(opened::add) }; t += 1_000 }
        assertEquals(listOf(0, 1, 2), opened)
        assertFalse(last.exempt)
    }

    @Test fun `tab bar without a known page is tolerated briefly`() {
        val g = inside()
        assertTrue(g.see(tab(null), 5_000).exempt)
        assertTrue(g.see(inbox, 6_000).exempt)
        assertTrue(g.see(tab(null), 9_000).exempt)
        assertFalse(g.see(tab(null), 11_000).exempt)
    }

    @Test fun `notifications and short blinks are not a reopening`() {
        val g = inside()
        g.see(ScreenSnapshot(DetectionRules.SYSTEM_UI_PACKAGE), 5_000)
        assertEquals(PauseGate.Result(true), g.see(snap("photo"), 20_000))
        g.see(home, 21_000)
        assertEquals(PauseGate.Result(true), g.see(snap("photo"), 21_500))
        g.see(home, 22_000)
        assertEquals(0, g.see(profile, 30_000).openInbox)
    }

    @Test fun `nothing is exempt outside a pause or for other apps`() {
        val g = inside()
        assertFalse(g.apply(feed, other, 5_000, paused = false).exempt)
        assertFalse(g.isWatching)
        assertFalse(g.apply(ScreenSnapshot("com.google.android.youtube"), Detection.OtherScreen(MonitoredApp.YOUTUBE), 6_000, true).exempt)
    }

    @Test fun `daily cap closes the rest of instagram but not youtube videos`() {
        val tr = SessionTracker { 0L }
        tr.restorePause(SavedPause(60_000, BlockReason.DAILY_CAP), 0)
        assertTrue(tr.update(1_000, other) is Action.Block)
        assertEquals(Action.None, tr.update(1_000, other, exempt = true))
        assertEquals(Action.None, tr.update(1_000, Detection.OtherScreen(MonitoredApp.YOUTUBE)))
    }
}
