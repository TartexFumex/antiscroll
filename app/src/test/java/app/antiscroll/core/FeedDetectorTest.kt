package app.antiscroll.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedDetectorTest {
    private val detector = FeedDetector()
    private val all = MonitoredApp.entries.toSet()
    private val yt = "com.google.android.youtube"
    private val ig = "com.instagram.android"

    @Test fun `youtube shorts player is a short feed`() {
        val s = ScreenSnapshot(yt, setOf("$yt:id/toolbar", "$yt:id/reel_recycler"))
        assertEquals(Detection.ShortFeed(MonitoredApp.YOUTUBE), detector.detect(s, all))
    }

    @Test fun `youtube home or long video is not a short feed`() {
        val s = ScreenSnapshot(yt, setOf("$yt:id/results", "$yt:id/watch_player"))
        assertEquals(Detection.OtherScreen(MonitoredApp.YOUTUBE), detector.detect(s, all))
    }

    @Test fun `instagram reels viewer is a short feed`() {
        val s = ScreenSnapshot(ig, setOf("$ig:id/clips_viewer_view_pager"))
        assertEquals(Detection.ShortFeed(MonitoredApp.INSTAGRAM), detector.detect(s, all))
    }

    @Test fun `instagram direct messages are not a short feed`() {
        val s = ScreenSnapshot(ig, setOf("$ig:id/direct_thread_view", "$ig:id/row_thread_composer_edittext"))
        assertEquals(Detection.OtherScreen(MonitoredApp.INSTAGRAM), detector.detect(s, all))
    }

    @Test fun `tiktok counts as a feed everywhere`() {
        assertEquals(Detection.ShortFeed(MonitoredApp.TIKTOK), detector.detect(ScreenSnapshot("com.zhiliaoapp.musically"), all))
        assertEquals(Detection.ShortFeed(MonitoredApp.TIKTOK), detector.detect(ScreenSnapshot("com.ss.android.ugc.trill"), all))
    }

    @Test fun `disabled app is ignored`() {
        val enabled = setOf(MonitoredApp.YOUTUBE, MonitoredApp.INSTAGRAM)
        assertEquals(Detection.Ignored, detector.detect(ScreenSnapshot("com.zhiliaoapp.musically"), enabled))
    }

    @Test fun `unknown or missing package is ignored`() {
        assertEquals(Detection.Ignored, detector.detect(ScreenSnapshot("com.whatsapp", setOf("$yt:id/reel_recycler")), all))
        assertEquals(Detection.Ignored, detector.detect(ScreenSnapshot(null), all))
    }

    @Test fun `full screen vertical pager is the fallback when ids changed`() {
        val s = ScreenSnapshot(yt, setOf("$yt:id/new_unknown_id"), fullScreenVerticalPager = true)
        assertEquals(Detection.ShortFeed(MonitoredApp.YOUTUBE), detector.detect(s, all))
    }

    @Test fun `custom rules replace defaults`() {
        val rules = DetectionRules(mapOf(MonitoredApp.YOUTUBE to setOf("$yt:id/shorts_v2")), emptySet(), emptySet())
        val d = FeedDetector(rules)
        assertEquals(Detection.ShortFeed(MonitoredApp.YOUTUBE), d.detect(ScreenSnapshot(yt, setOf("$yt:id/shorts_v2")), all))
        assertEquals(Detection.OtherScreen(MonitoredApp.YOUTUBE), d.detect(ScreenSnapshot(yt, setOf("$yt:id/reel_recycler")), all))
        assertEquals(Detection.OtherScreen(MonitoredApp.TIKTOK), d.detect(ScreenSnapshot("com.zhiliaoapp.musically"), all))
    }

    @Test fun `youtube home feed list is not taken for a shorts pager`() {
        assertFalse(detector.isShortsPager("androidx.recyclerview.widget.RecyclerView", 2200, 2400, canScrollDown = true))
    }

    @Test fun `full screen vertical view pager is a shorts pager`() {
        assertTrue(detector.isShortsPager("androidx.viewpager2.widget.ViewPager2", 2300, 2400, canScrollDown = true))
        assertFalse(detector.isShortsPager("androidx.viewpager.widget.ViewPager", 1200, 2400, canScrollDown = true))
        assertFalse(detector.isShortsPager("androidx.viewpager2.widget.ViewPager2", 2300, 2400, canScrollDown = false))
        assertFalse(detector.isShortsPager(null, 2300, 2400, canScrollDown = true))
    }

    @Test fun `only large vertical scrolls are video swipes`() {
        assertTrue(detector.isVideoSwipe(2000, 2400))
        assertTrue(detector.isVideoSwipe(-1300, 2400))
        assertFalse(detector.isVideoSwipe(300, 2400))
        assertFalse(detector.isVideoSwipe(2000, 0))
    }
}
