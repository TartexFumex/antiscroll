package app.antiscroll.core

import app.antiscroll.core.Limits.Companion.MINUTE
import app.antiscroll.core.Limits.Companion.SECOND
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedScrollMeterTest {
    /** Scroll continu : un défilement toutes les [every] ms pendant [ms]. Renvoie vrai si fermé. */
    private fun FeedScrollMeter.scroll(from: Long, ms: Long, every: Long = 300): Boolean {
        var closed = false
        var t = from
        while (t <= from + ms) { closed = onScroll(t) || closed; t += every }
        return closed
    }

    @Test fun `continuous scrolling closes the feed after the budget`() {
        val m = FeedScrollMeter(budgetMs = 2 * MINUTE)
        assertFalse(m.scroll(0, 110 * SECOND))
        assertTrue(m.scroll(110 * SECOND + 300, 15 * SECOND))
    }

    @Test fun `pauses between scrolls do not count`() {
        val m = FeedScrollMeter(budgetMs = 2 * MINUTE)
        // 30 défilements isolés, un toutes les 30 s pendant 15 min : 30 s comptées seulement.
        var t = 0L
        repeat(30) { assertFalse(m.onScroll(t)); t += 30 * SECOND }
        assertEquals(30 * SECOND, m.activeMs)
    }

    @Test fun `reading posts while scrolling counts`() {
        val m = FeedScrollMeter(budgetMs = MINUTE)
        // Un post toutes les 8 s : au bout d'une minute sur le fil, il est fermé.
        var t = 0L
        var i = 0
        var closed = false
        while (t <= 80 * SECOND) { closed = m.onScroll(t, position = i++) || closed; t += 8 * SECOND }
        assertTrue(closed)
    }

    @Test fun `a change of the last visible post is a scroll`() {
        val m = FeedScrollMeter(budgetMs = MINUTE)
        m.onScroll(0, position = 0, end = 1)
        m.onScroll(SECOND, position = 1, end = 2)
        assertEquals(SECOND, m.activeMs)
        // Même posts visibles : rien ne compte.
        m.onScroll(5 * SECOND, position = 1, end = 2)
        assertEquals(SECOND, m.activeMs)
        // Seul le dernier post visible change : c'est un défilement.
        m.onScroll(10 * SECOND, position = 1, end = 3)
        assertEquals(10 * SECOND, m.activeMs)
    }

    @Test fun `the first post sliding on screen is a scroll`() {
        val m = FeedScrollMeter(budgetMs = MINUTE)
        m.onScroll(0, position = 4, end = 5, offset = 300)
        // La vidéo se lance : rien ne bouge.
        m.onScroll(SECOND, position = 4, end = 5, offset = 300)
        assertEquals(0L, m.activeMs)
        // On fait glisser le post de 200 px : c'est du scroll.
        m.onScroll(2 * SECOND, position = 4, end = 5, offset = 100)
        assertEquals(SECOND, m.activeMs)
        m.onScroll(3 * SECOND, position = 4, end = 5, offset = 90)
        assertEquals(SECOND, m.activeMs)
    }

    @Test fun `once over budget every new scroll closes again`() {
        val m = FeedScrollMeter(budgetMs = MINUTE)
        m.scroll(0, MINUTE)
        assertTrue(m.onScroll(2 * MINUTE))
        assertTrue(m.onScroll(8 * MINUTE))
    }

    @Test fun `scroll events without movement do not use the budget`() {
        val m = FeedScrollMeter(budgetMs = MINUTE)
        // L'appli envoie des défilements toute seule sans que le fil bouge (vidéo, mise en page).
        var t = 0L
        while (t <= 5 * MINUTE) { assertFalse(m.onScroll(t, position = 3)); t += 300 }
        assertEquals(0L, m.activeMs)
    }

    @Test fun `opening the app does not use the budget`() {
        val m = FeedScrollMeter(budgetMs = MINUTE)
        m.onAppOpened(0)
        var t = 0L
        while (t < 2 * SECOND) { m.onScroll(t); t += 100 }
        assertEquals(0L, m.activeMs)
    }

    @Test fun `reopening the app gives the budget back`() {
        val m = FeedScrollMeter(budgetMs = MINUTE)
        m.scroll(0, MINUTE)
        assertTrue(m.isExhausted)
        val open = 2 * MINUTE
        m.onAppOpened(open)
        assertFalse(m.isExhausted)
        assertEquals(0L, m.activeMs)
        // L'appli s'affiche (défilements automatiques), puis on fait défiler le fil.
        assertFalse(m.onScroll(open + 100, position = 0))
        assertFalse(m.onScroll(open + 3 * SECOND, position = 1))
        assertEquals(SECOND, m.activeMs)
    }

    @Test fun `without a position scrolls after opening count`() {
        val m = FeedScrollMeter(budgetMs = MINUTE)
        m.onAppOpened(0)
        m.onScroll(500)
        assertEquals(0L, m.activeMs)
        m.onScroll(3 * SECOND)
        assertEquals(SECOND, m.activeMs)
    }

    @Test fun `a long rest gives the budget back`() {
        val m = FeedScrollMeter(budgetMs = MINUTE)
        m.scroll(0, MINUTE)
        assertFalse(m.onScroll(MINUTE + 11 * MINUTE))
    }

    @Test fun `budget follows the setting`() {
        val m = FeedScrollMeter(budgetMs = 5 * MINUTE)
        assertFalse(m.scroll(0, 4 * MINUTE))
        m.budgetMs = MINUTE
        assertTrue(m.onScroll(4 * MINUTE + 300))
    }

    @Test fun `vertical scrolls count, horizontal ones do not`() {
        assertTrue(FeedScrollMeter.isFeedScroll(0, 800, 2000, 2400))
        assertTrue(FeedScrollMeter.isFeedScroll(10, -300, 2000, 2400))
        // Barre des stories ou carrousel : défilement horizontal.
        assertFalse(FeedScrollMeter.isFeedScroll(600, 0, 300, 2400))
        assertFalse(FeedScrollMeter.isFeedScroll(600, 20, 300, 2400))
    }

    @Test fun `without distances only tall lists count`() {
        assertTrue(FeedScrollMeter.isFeedScroll(0, 0, 2000, 2400))
        assertFalse(FeedScrollMeter.isFeedScroll(0, 0, 350, 2400))
    }

    @Test fun `stories, messages and a watched video are not feed screens`() {
        val r = DetectionRules.DEFAULT
        assertTrue(r.isScrollableFeedScreen(setOf("com.instagram.android:id/feed_tab")))
        assertFalse(r.isScrollableFeedScreen(setOf("com.instagram.android:id/reel_viewer_root")))
        assertFalse(r.isScrollableFeedScreen(setOf("com.instagram.android:id/row_thread_composer_edittext")))
        assertFalse(r.isScrollableFeedScreen(setOf("com.google.android.youtube:id/watch_player")))
        assertFalse(r.isScrollableFeedScreen(setOf("com.instagram.android:id/inbox_refreshable_thread_list_recyclerview")))
    }
}
