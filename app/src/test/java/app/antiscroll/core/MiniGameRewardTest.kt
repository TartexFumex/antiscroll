package app.antiscroll.core

import app.antiscroll.core.Limits.Companion.MINUTE
import app.antiscroll.core.Limits.Companion.SECOND
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Mode classique : mini-jeux sur l'écran de blocage pour gagner du temps. */
class MiniGameRewardTest {
    private val reels = Detection.ShortFeed(MonitoredApp.INSTAGRAM)
    private val home = Detection.Ignored
    private val dms = Detection.OtherScreen(MonitoredApp.INSTAGRAM)
    private val day = 24 * 60 * MINUTE

    private fun tracker(limits: Limits = Limits()) = SessionTracker(limits) { it / day }

    /** Regarde des Reels seconde par seconde jusqu'au premier blocage ; renvoie l'action et l'heure. */
    private fun SessionTracker.watchUntilBlocked(from: Long = 0): Pair<Action.Block, Long> {
        var t = from
        while (true) {
            val a = update(t, reels)
            if (a is Action.Block) return a to t
            t += SECOND
            check(t < from + day) { "jamais bloqué" }
        }
    }

    @Test fun `session limit win cuts 10 percent of the remaining pause`() {
        val tr = tracker()
        val (block, t) = tr.watchUntilBlocked()
        assertEquals(BlockReason.SESSION_LIMIT, block.reason)
        assertEquals(BlockReason.SESSION_LIMIT, tr.miniGameCause(t + MINUTE))
        // 4 min restantes à t + 1 min : 24 s de moins.
        val reward = tr.onMiniGameWon(t + MINUTE) as MiniGameReward.PauseShortened
        assertEquals(24 * SECOND, reward.savedMs)
        assertEquals(block.untilMs - 24 * SECOND, reward.untilMs)
        assertEquals(reward.untilMs, tr.state.blockedUntilMs)
    }

    @Test fun `the shortened pause is applied by the tracker`() {
        val tr = tracker()
        val (block, t) = tr.watchUntilBlocked()
        val reward = tr.onMiniGameWon(t) as MiniGameReward.PauseShortened
        assertEquals(30 * SECOND, reward.savedMs)
        // Encore bloqué juste avant la nouvelle fin, libre juste après (l'ancienne fin n'est pas atteinte).
        assertTrue(tr.update(reward.untilMs - SECOND, dms) is Action.Block)
        assertEquals(Action.None, tr.update(reward.untilMs + SECOND, home))
        assertTrue(reward.untilMs + SECOND < block.untilMs)
        assertNull(tr.state.blockedUntilMs)
    }

    @Test fun `playing again keeps cutting the remaining pause`() {
        val tr = tracker()
        val (_, t) = tr.watchUntilBlocked()
        val first = tr.onMiniGameWon(t) as MiniGameReward.PauseShortened
        val second = tr.onMiniGameWon(t) as MiniGameReward.PauseShortened
        assertEquals(27 * SECOND, second.savedMs)
        assertEquals(first.untilMs - 27 * SECOND, second.untilMs)
    }

    @Test fun `daily cap win gives back 5 percent of the cap and lifts the block`() {
        val tr = tracker(Limits(dailyCapMs = 60 * MINUTE, sessionMaxMs = 2 * 60 * MINUTE))
        val (block, t) = tr.watchUntilBlocked()
        assertEquals(BlockReason.DAILY_CAP, block.reason)
        // Pendant la pause, la cause reste le plafond (l'écran affiche « Toujours en pause »).
        assertTrue(tr.update(t + SECOND, dms) is Action.Block)
        assertEquals(BlockReason.DAILY_CAP, tr.miniGameCause(t + SECOND))
        val reward = tr.onMiniGameWon(t + 2 * SECOND) as MiniGameReward.DayExtended
        assertEquals(3 * MINUTE, reward.addedMs)
        assertNull(tr.state.blockedUntilMs)
        assertEquals(3 * MINUTE, tr.state.dailyBonusMs)
        // On peut regarder environ 3 min de plus avant le prochain blocage.
        val (again, t2) = tr.watchUntilBlocked(t + 3 * SECOND)
        assertEquals(BlockReason.DAILY_CAP, again.reason)
        assertTrue(t2 - t in (3 * MINUTE - 5 * SECOND)..(3 * MINUTE + 5 * SECOND))
    }

    @Test fun `without a mini game the daily cap keeps blocking after the pause`() {
        val tr = tracker(Limits(dailyCapMs = 60 * MINUTE, sessionMaxMs = 2 * 60 * MINUTE))
        val (block, _) = tr.watchUntilBlocked()
        tr.update(block.untilMs + SECOND, home)
        tr.update(block.untilMs + 2 * SECOND, reels)
        assertTrue(tr.update(block.untilMs + 3 * SECOND, reels) is Action.Block)
    }

    @Test fun `bonus is saved with the day and dropped the next day`() {
        val tr = tracker(Limits(dailyCapMs = 20 * MINUTE, sessionMaxMs = 2 * 60 * MINUTE))
        val (_, t) = tr.watchUntilBlocked()
        tr.onMiniGameWon(t)
        val saved = tr.state.toDayStats()!!
        assertEquals(MINUTE, saved.bonusMs)
        val restarted = tracker(Limits(dailyCapMs = 20 * MINUTE))
        restarted.restore(saved, t + SECOND)
        assertEquals(MINUTE, restarted.state.dailyBonusMs)
        restarted.update(day + SECOND, home)
        assertEquals(0, restarted.state.dailyBonusMs)
    }

    @Test fun `no mini game outside a block, after the pause, or in hardcore`() {
        val tr = tracker()
        assertNull(tr.miniGameCause(0))
        assertNull(tr.onMiniGameWon(0))
        val (block, _) = tr.watchUntilBlocked()
        assertNull(tr.miniGameCause(block.untilMs))
        assertNull(tr.onMiniGameWon(block.untilMs + SECOND))
        val hard = tracker(Limits(hardcore = true))
        hard.update(0, reels)
        assertNull(hard.onMiniGameWon(SECOND))
    }

    @Test fun `offer texts`() {
        assertEquals("Réussis le mini-jeu : 10 % d'attente en moins.", miniGameOfferText(BlockReason.SESSION_LIMIT, null))
        assertEquals("Réussis le mini-jeu : 3 min de plus aujourd'hui.", miniGameOfferText(BlockReason.DAILY_CAP, 60 * MINUTE))
        assertEquals("Réussis le mini-jeu : 45 s de plus aujourd'hui.", miniGameOfferText(BlockReason.DAILY_CAP, 15 * MINUTE))
        assertEquals("1 min 30", formatGain(90 * SECOND))
    }
}
