package app.antiscroll.core

import app.antiscroll.core.Limits.Companion.MINUTE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedFeedGateTest {
    private val ig = "com.instagram.android"
    private val yt = "com.google.android.youtube"
    private val reels = Detection.ShortFeed(MonitoredApp.INSTAGRAM)
    private val shorts = Detection.ShortFeed(MonitoredApp.YOUTUBE)
    private val sharedReel = reels.copy(shared = true)
    private val dmScreen = ScreenSnapshot(ig, setOf("$ig:id/row_thread_composer_edittext"))
    private val igHome = ScreenSnapshot(ig, setOf("$ig:id/feed_tab"))
    private val reelsScreen = ScreenSnapshot(ig, setOf("$ig:id/clips_viewer_view_pager"))
    private val h = 2400

    /** Ouvre un reel depuis une conversation Instagram à l'instant 0. */
    private fun openedFromDm() = SharedFeedGate().also {
        it.apply(dmScreen, Detection.OtherScreen(MonitoredApp.INSTAGRAM), 0)
        assertEquals(sharedReel, it.apply(reelsScreen, reels, 0))
    }

    @Test fun `reel opened from an instagram conversation is shared`() {
        val g = openedFromDm()
        assertEquals(sharedReel, g.apply(reelsScreen, reels, 30_000))
    }

    @Test fun `reels tab opened from the home feed is not shared`() {
        val g = SharedFeedGate()
        g.apply(igHome, Detection.OtherScreen(MonitoredApp.INSTAGRAM), 0)
        assertEquals(reels, g.apply(reelsScreen, reels, 0))
    }

    @Test fun `short opened from a whatsapp link is shared`() {
        val g = SharedFeedGate()
        g.apply(ScreenSnapshot("com.whatsapp"), Detection.Ignored, 0)
        assertEquals(shorts.copy(shared = true), g.apply(ScreenSnapshot(yt), shorts, 0))
    }

    @Test fun `opening from the launcher is not shared`() {
        val g = SharedFeedGate()
        g.apply(ScreenSnapshot("com.google.android.apps.nexuslauncher"), Detection.Ignored, 0)
        val tiktok = Detection.ShortFeed(MonitoredApp.TIKTOK)
        assertEquals(tiktok, g.apply(ScreenSnapshot("com.zhiliaoapp.musically"), tiktok, 0))
    }

    @Test fun `a scroll of unknown distance ends the shared reel, as instagram reports none`() {
        val g = openedFromDm()
        assertTrue(g.onScroll(deltaY = 0, itemIndex = -1, screenHeight = h, nowMs = 5_000))
        assertEquals(reels, g.apply(reelsScreen, reels, 1_000))
    }

    @Test fun `a large swipe ends the shared reel`() {
        val g = openedFromDm()
        assertTrue(g.onScroll(deltaY = 2000, itemIndex = -1, screenHeight = h, nowMs = 5_000))
    }

    @Test fun `moving to another item ends the shared reel even with a small scroll`() {
        val g2 = openedFromDm()
        assertFalse(g2.onScroll(deltaY = 100, itemIndex = 4, screenHeight = h, nowMs = 5_000))
        assertTrue(g2.onScroll(deltaY = 100, itemIndex = 5, screenHeight = h, nowMs = 5_000))
    }

    @Test fun `a small known scroll on the same reel keeps it`() {
        val g = openedFromDm()
        assertFalse(g.onScroll(deltaY = 150, itemIndex = 0, screenHeight = h, nowMs = 5_000))
        assertFalse(g.onScroll(deltaY = -150, itemIndex = 0, screenHeight = h, nowMs = 5_000))
        assertEquals(sharedReel, g.apply(reelsScreen, reels, 10_000))
    }

    @Test fun `scrolls while the reel is opening are ignored`() {
        val g = openedFromDm()
        assertFalse(g.onScroll(deltaY = 0, itemIndex = 0, screenHeight = h, nowMs = 500))
        assertEquals(sharedReel, g.apply(reelsScreen, reels, 1_000))
        assertTrue(g.onScroll(deltaY = 0, itemIndex = 1, screenHeight = h, nowMs = 5_000))
    }

    @Test fun `a shared reel lasts three minutes at most`() {
        val g = openedFromDm()
        assertEquals(sharedReel, g.apply(reelsScreen, reels, 3 * MINUTE))
        assertEquals(reels, g.apply(reelsScreen, reels, 3 * MINUTE + 1))
        assertEquals(reels, g.apply(reelsScreen, reels, 3 * MINUTE + 2))
    }

    @Test fun `scrolls outside a shared reel change nothing`() {
        val g = SharedFeedGate()
        g.apply(igHome, Detection.OtherScreen(MonitoredApp.INSTAGRAM), 0)
        g.apply(reelsScreen, reels, 0)
        assertFalse(g.onScroll(0, -1, h, 5_000))
    }

    @Test fun `notification shade does not change where the reel came from`() {
        val g = SharedFeedGate()
        g.apply(dmScreen, Detection.OtherScreen(MonitoredApp.INSTAGRAM), 0)
        g.apply(ScreenSnapshot("com.android.systemui"), Detection.Ignored, 0)
        assertEquals(sharedReel, g.apply(reelsScreen, reels, 0))
    }

    @Test fun `going back to the conversation and opening another reel is shared again`() {
        val g = openedFromDm()
        g.onScroll(0, -1, h, 5_000)
        g.apply(dmScreen, Detection.OtherScreen(MonitoredApp.INSTAGRAM), 5 * MINUTE)
        assertEquals(sharedReel, g.apply(reelsScreen, reels, 5 * MINUTE))
    }

    /* ---------- Ajouts : reels reçus en DM ---------- */

    private val tabsHome = ScreenSnapshot(ig, setOf("$ig:id/tab_bar", "$ig:id/feed_tab"))
    private val unknownThread = ScreenSnapshot(ig, setOf("$ig:id/unknown_thread"))
    private val other = Detection.OtherScreen(MonitoredApp.INSTAGRAM)

    @Test fun `scroll events without movement keep the shared reel`() {
        val g = openedFromDm()
        // La vidéo se lit : Instagram envoie des défilements sans distance, sur le même reel.
        assertFalse(g.onScroll(deltaY = 0, itemIndex = 0, screenHeight = h, nowMs = 2_000, offset = 0))
        assertFalse(g.onScroll(deltaY = 0, itemIndex = 0, screenHeight = h, nowMs = 9_000, offset = 0))
        assertFalse(g.onScroll(deltaY = 0, itemIndex = 0, screenHeight = h, nowMs = 20_000, offset = 0))
        assertEquals(sharedReel, g.apply(reelsScreen, reels, 25_000))
    }

    @Test fun `sliding the reel away ends it`() {
        val g = openedFromDm()
        g.onScroll(deltaY = 0, itemIndex = 0, screenHeight = h, nowMs = 2_000, offset = 0)
        assertTrue(g.onScroll(deltaY = 0, itemIndex = 0, screenHeight = h, nowMs = 9_000, offset = -900))
    }

    @Test fun `reel opened from an unrecognised screen without tabs is shared once the tab bar was seen`() {
        val g = SharedFeedGate()
        g.apply(tabsHome, other, 0)
        g.apply(unknownThread, other, 1_000)
        assertEquals(sharedReel, g.apply(reelsScreen, reels, 2_000))
    }

    @Test fun `without ever seeing the tab bar a screen without tabs proves nothing`() {
        val g = SharedFeedGate()
        g.apply(unknownThread, other, 0)
        assertEquals(reels, g.apply(reelsScreen, reels, 1_000))
    }

    @Test fun `reels tab and reels from the feed stay blocked`() {
        val g = SharedFeedGate()
        // Depuis l'accueil (barre visible), même si l'onglet Reels cache la barre.
        g.apply(tabsHome, other, 0)
        assertEquals(reels, g.apply(reelsScreen, reels, 1_000))
        g.apply(tabsHome, other, 2_000)
        assertEquals(reels, g.apply(ScreenSnapshot(ig, reelsScreen.viewIds + "$ig:id/tab_bar"), reels, 3_000))
    }
}
