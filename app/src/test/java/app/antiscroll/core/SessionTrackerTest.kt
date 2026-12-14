package app.antiscroll.core

import app.antiscroll.core.Limits.Companion.MINUTE
import app.antiscroll.core.Limits.Companion.SECOND
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionTrackerTest {
    private val reels = Detection.ShortFeed(MonitoredApp.INSTAGRAM)
    private val shorts = Detection.ShortFeed(MonitoredApp.YOUTUBE)
    private val dms = Detection.OtherScreen(MonitoredApp.INSTAGRAM)
    private val home = Detection.Ignored

    /** Jour = tranche de 24 h depuis 0, pour tester le changement de jour sans fuseau. */
    private fun tracker(limits: Limits = Limits()) = SessionTracker(limits) { it / (24 * 60 * MINUTE) }

    /** Simule une seconde par seconde dans [d] pendant [ms] ; renvoie la dernière action non nulle. */
    private fun SessionTracker.run(from: Long, ms: Long, d: Detection): Pair<Long, List<Action>> {
        val actions = mutableListOf<Action>()
        var t = from
        while (t <= from + ms) {
            val a = update(t, d)
            if (a != Action.None) actions += a
            t += SECOND
        }
        return (from + ms) to actions
    }

    @Test fun `time only counts in the short feed`() {
        val tr = tracker()
        var (t, _) = tr.run(0, 3 * MINUTE, reels)
        t = tr.run(t + SECOND, 5 * MINUTE, dms).first
        tr.run(t + SECOND, 1 * MINUTE, home)
        assertEquals(3 * MINUTE, tr.state.todayMs)
    }

    @Test fun `warns once at 80 percent`() {
        val tr = tracker()
        val (_, actions) = tr.run(0, 17 * MINUTE, reels)
        val warns = actions.filterIsInstance<Action.Warn>()
        assertEquals(1, warns.size)
        assertEquals(4 * MINUTE, warns.single().remainingMs)
        assertEquals(MonitoredApp.INSTAGRAM, warns.single().app)
    }

    @Test fun `no warning when disabled`() {
        val tr = tracker(Limits(warnEnabled = false))
        assertTrue(tr.run(0, 19 * MINUTE, reels).second.isEmpty())
    }

    @Test fun `blocks at the session limit for the cooldown duration`() {
        val tr = tracker()
        val (_, actions) = tr.run(0, 20 * MINUTE, reels)
        val block = actions.last() as Action.Block
        assertEquals(BlockReason.SESSION_LIMIT, block.reason)
        assertEquals(MonitoredApp.INSTAGRAM, block.app)
        assertEquals(20 * MINUTE + 5 * MINUTE, block.untilMs)
        assertEquals(1, tr.state.blocksToday)
        assertEquals(0, tr.state.sessionMs)
    }

    @Test fun `reopening any monitored app during cooldown blocks again`() {
        val tr = tracker()
        tr.run(0, 20 * MINUTE, reels)
        val t = 22 * MINUTE
        assertEquals(Action.Block(25 * MINUTE, BlockReason.COOLDOWN, MonitoredApp.INSTAGRAM), tr.update(t, dms))
        assertEquals(Action.Block(25 * MINUTE, BlockReason.COOLDOWN, MonitoredApp.YOUTUBE), tr.update(t + SECOND, shorts))
        assertEquals(Action.None, tr.update(t + 2 * SECOND, home))
    }

    @Test fun `cooldown ends and a fresh session starts`() {
        val tr = tracker()
        tr.run(0, 20 * MINUTE, reels)
        assertEquals(Action.None, tr.update(25 * MINUTE, home))
        assertNull(tr.state.blockedUntilMs)
        tr.run(25 * MINUTE + SECOND, MINUTE, reels)
        assertEquals(MINUTE, tr.state.sessionMs)
    }

    @Test fun `short exit keeps the session, long exit resets it`() {
        val tr = tracker()
        var t = tr.run(0, 10 * MINUTE, reels).first
        t = tr.run(t + SECOND, MINUTE, dms).first
        t = tr.run(t + SECOND, MINUTE, reels).first
        assertEquals(11 * MINUTE, tr.state.sessionMs)
        t = tr.run(t + SECOND, 3 * MINUTE, home).first
        tr.run(t + SECOND, MINUTE, reels)
        assertEquals(MINUTE, tr.state.sessionMs)
        assertEquals(12 * MINUTE, tr.state.todayMs)
    }

    @Test fun `session continues across apps`() {
        val tr = tracker()
        val t = tr.run(0, 10 * MINUTE, reels).first
        tr.run(t, 5 * MINUTE, shorts)
        assertEquals(15 * MINUTE, tr.state.sessionMs)
    }

    @Test fun `daily cap blocks even with short sessions`() {
        val tr = tracker(Limits(dailyCapMs = 15 * MINUTE))
        var t = 0L
        repeat(3) {
            t = tr.run(t, 4 * MINUTE, reels).first
            t = tr.run(t + SECOND, 10 * MINUTE, home).first + SECOND
        }
        val (_, actions) = tr.run(t, 4 * MINUTE, reels)
        val first = actions.filterIsInstance<Action.Block>().first()
        assertEquals(BlockReason.DAILY_CAP, first.reason)
    }

    @Test fun `gaps between events are capped`() {
        val tr = tracker()
        tr.update(0, reels)
        tr.update(5 * MINUTE, reels)
        assertEquals(10 * SECOND, tr.state.sessionMs)
    }

    @Test fun `counters reset on a new day`() {
        val tr = tracker()
        tr.run(0, 5 * MINUTE, reels)
        tr.onSwipe()
        tr.update(24 * 60 * MINUTE + SECOND, home)
        assertEquals(0, tr.state.todayMs)
        assertEquals(0, tr.state.swipesToday)
    }

    @Test fun `swipes are only counted in the feed`() {
        val tr = tracker()
        tr.update(0, dms); tr.onSwipe()
        tr.update(SECOND, reels); tr.onSwipe(); tr.onSwipe()
        assertEquals(2, tr.state.swipesToday)
    }

    @Test fun `time is split per app`() {
        val tr = tracker()
        val t = tr.run(0, 3 * MINUTE, reels).first
        tr.run(t, 2 * MINUTE, shorts)
        assertEquals(3 * MINUTE, tr.state.todayByApp[MonitoredApp.INSTAGRAM])
        assertEquals(2 * MINUTE, tr.state.todayByApp[MonitoredApp.YOUTUBE])
        assertEquals(5 * MINUTE, tr.state.todayMs)
    }

    @Test fun `restore resumes today's counters after a restart`() {
        val tr = tracker()
        tr.restore(DayStats(0, mapOf(MonitoredApp.YOUTUBE to 7 * MINUTE), blocks = 2), nowMs = 10 * MINUTE)
        tr.run(10 * MINUTE, MINUTE, shorts)
        assertEquals(8 * MINUTE, tr.state.todayByApp[MonitoredApp.YOUTUBE])
        assertEquals(2, tr.state.blocksToday)
        assertEquals(DayStats(0, mapOf(MonitoredApp.YOUTUBE to 8 * MINUTE), 2), tr.state.toDayStats())
    }

    @Test fun `restore ignores another day`() {
        val tr = tracker()
        tr.restore(DayStats(5, mapOf(MonitoredApp.YOUTUBE to 7 * MINUTE)), nowMs = 0)
        assertEquals(0, tr.state.todayMs)
    }

    @Test fun `limits can change live`() {
        val tr = tracker()
        val t = tr.run(0, 6 * MINUTE, reels).first
        tr.limits = Limits(sessionMaxMs = 5 * MINUTE)
        assertTrue(tr.update(t + SECOND, reels) is Action.Block)
    }

    /* ---------- Mode hardcore ---------- */

    @Test fun `hardcore ejects as soon as the feed opens`() {
        val tr = tracker(Limits(hardcore = true))
        assertEquals(Action.None, tr.update(0, home))
        assertEquals(Action.Eject(MonitoredApp.INSTAGRAM, entered = true), tr.update(SECOND, reels))
        assertEquals(1, tr.state.blocksToday)
    }

    @Test fun `hardcore keeps ejecting while the feed stays on screen but counts one closing`() {
        val tr = tracker(Limits(hardcore = true))
        val (_, actions) = tr.run(0, 5 * SECOND, shorts)
        assertEquals(Action.Eject(MonitoredApp.YOUTUBE, entered = true), actions.first())
        assertTrue(actions.drop(1).all { it == Action.Eject(MonitoredApp.YOUTUBE, entered = false) })
        assertEquals(1, tr.state.blocksToday)
    }

    @Test fun `hardcore counts each reopening`() {
        val tr = tracker(Limits(hardcore = true))
        tr.update(0, reels)
        tr.update(SECOND, home)
        assertEquals(Action.Eject(MonitoredApp.YOUTUBE, entered = true), tr.update(2 * SECOND, shorts))
        tr.update(3 * SECOND, dms)
        assertEquals(Action.Eject(MonitoredApp.INSTAGRAM, entered = true), tr.update(4 * SECOND, reels))
        assertEquals(3, tr.state.blocksToday)
    }

    @Test fun `hardcore leaves other screens of the app alone`() {
        val tr = tracker(Limits(hardcore = true))
        assertTrue(tr.run(0, MINUTE, dms).second.isEmpty())
    }

    @Test fun `hardcore ignores time limits and never counts down`() {
        val tr = tracker(Limits(hardcore = true, sessionMaxMs = 5 * MINUTE, dailyCapMs = 10 * MINUTE))
        val (_, actions) = tr.run(0, 30 * MINUTE, reels)
        assertTrue(actions.all { it is Action.Eject })
        assertEquals(0, tr.state.todayMs)
        assertEquals(0, tr.state.sessionMs)
        assertNull(tr.state.blockedUntilMs)
    }

    @Test fun `switching to hardcore during a cooldown ejects instead of blocking`() {
        val tr = tracker()
        tr.run(0, 20 * MINUTE, reels)
        tr.limits = Limits(hardcore = true)
        assertEquals(Action.Eject(MonitoredApp.INSTAGRAM, entered = true), tr.update(21 * MINUTE, reels))
        assertNull(tr.state.blockedUntilMs)
        assertEquals(Action.None, tr.update(21 * MINUTE + SECOND, home))
    }

    @Test fun `leaving hardcore restores the normal limits`() {
        val tr = tracker(Limits(hardcore = true))
        tr.update(0, reels)
        tr.update(SECOND, home)
        tr.limits = Limits()
        val (_, actions) = tr.run(10 * MINUTE, 20 * MINUTE, reels)
        assertEquals(BlockReason.SESSION_LIMIT, (actions.last() as Action.Block).reason)
    }

    @Test fun `hardcore lets a reel sent in a message play, then closes on the next swipe`() {
        val tr = tracker(Limits(hardcore = true))
        val sent = Detection.ShortFeed(MonitoredApp.INSTAGRAM, shared = true)
        assertTrue(tr.run(0, MINUTE, sent).second.isEmpty())
        assertEquals(0, tr.state.blocksToday)
        assertEquals(Action.Eject(MonitoredApp.INSTAGRAM, entered = true), tr.update(MINUTE + SECOND, reels))
    }

    @Test fun `a feed closed for too much scrolling counts as a closing`() {
        val tr = tracker(Limits(hardcore = true))
        tr.onFeedClosed(0)
        tr.onFeedClosed(MINUTE)
        assertEquals(2, tr.state.blocksToday)
    }
}
