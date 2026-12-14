package app.antiscroll.core

import org.junit.Assert.assertEquals
import org.junit.Test

class SharedFeedGateTest {
    private val ig = "com.instagram.android"
    private val yt = "com.google.android.youtube"
    private val reels = Detection.ShortFeed(MonitoredApp.INSTAGRAM)
    private val shorts = Detection.ShortFeed(MonitoredApp.YOUTUBE)
    private val dmScreen = ScreenSnapshot(ig, setOf("$ig:id/row_thread_composer_edittext"))
    private val igHome = ScreenSnapshot(ig, setOf("$ig:id/feed_tab"))
    private val reelsScreen = ScreenSnapshot(ig, setOf("$ig:id/clips_viewer_view_pager"))

    @Test fun `reel opened from an instagram conversation is shared`() {
        val g = SharedFeedGate()
        g.apply(dmScreen, Detection.OtherScreen(MonitoredApp.INSTAGRAM))
        assertEquals(reels.copy(shared = true), g.apply(reelsScreen, reels))
        assertEquals(reels.copy(shared = true), g.apply(reelsScreen, reels))
    }

    @Test fun `reels tab opened from the home feed is not shared`() {
        val g = SharedFeedGate()
        g.apply(igHome, Detection.OtherScreen(MonitoredApp.INSTAGRAM))
        assertEquals(reels, g.apply(reelsScreen, reels))
    }

    @Test fun `short opened from a whatsapp link is shared`() {
        val g = SharedFeedGate()
        g.apply(ScreenSnapshot("com.whatsapp"), Detection.Ignored)
        assertEquals(shorts.copy(shared = true), g.apply(ScreenSnapshot(yt), shorts))
    }

    @Test fun `opening from the launcher is not shared`() {
        val g = SharedFeedGate()
        g.apply(ScreenSnapshot("com.google.android.apps.nexuslauncher"), Detection.Ignored)
        val tiktok = Detection.ShortFeed(MonitoredApp.TIKTOK)
        assertEquals(tiktok, g.apply(ScreenSnapshot("com.zhiliaoapp.musically"), tiktok))
    }

    @Test fun `swiping to the next video ends the shared reel`() {
        val g = SharedFeedGate()
        g.apply(dmScreen, Detection.OtherScreen(MonitoredApp.INSTAGRAM))
        val shared = g.apply(reelsScreen, reels)
        assertEquals(reels, g.onVideoSwipe(shared))
        assertEquals(reels, g.apply(reelsScreen, reels))
    }

    @Test fun `notification shade does not change where the reel came from`() {
        val g = SharedFeedGate()
        g.apply(dmScreen, Detection.OtherScreen(MonitoredApp.INSTAGRAM))
        g.apply(ScreenSnapshot("com.android.systemui"), Detection.Ignored)
        assertEquals(reels.copy(shared = true), g.apply(reelsScreen, reels))
    }

    @Test fun `going back to the conversation and opening another reel is shared again`() {
        val g = SharedFeedGate()
        g.apply(dmScreen, Detection.OtherScreen(MonitoredApp.INSTAGRAM))
        g.onVideoSwipe(g.apply(reelsScreen, reels))
        g.apply(dmScreen, Detection.OtherScreen(MonitoredApp.INSTAGRAM))
        assertEquals(reels.copy(shared = true), g.apply(reelsScreen, reels))
    }
}
