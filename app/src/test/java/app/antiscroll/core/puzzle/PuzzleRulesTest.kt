package app.antiscroll.core.puzzle

import app.antiscroll.core.Limits.Companion.SECOND
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PuzzleRulesTest {
    private val fixed = listOf(
        Arithmetic(2, Arithmetic.Op.PLUS, 3),
        NumberOrder(listOf(2, 1)),
        MemoryGrid(setOf(0, 4)),
    )
    private var draws = 0
    private val rules = PuzzleRules { draws++; fixed }

    @Test fun `a new series starts at the first puzzle with a full minute`() {
        val s = rules.newSeries(nowMs = 1_000)
        assertEquals(0, s.index)
        assertEquals(1, s.step)
        assertEquals(3, s.size)
        assertEquals(1, s.attempt)
        assertEquals(60 * SECOND, s.remainingMs(1_000))
        assertEquals(15 * SECOND, s.remainingMs(46_000))
        assertEquals(0, s.remainingMs(70_000))
    }

    @Test fun `solving the three puzzles in time unlocks`() {
        var s = rules.newSeries(0)
        s = (rules.onSolved(s, 10 * SECOND) as SeriesStep.Next).series
        assertEquals(2, s.step)
        s = (rules.onSolved(s, 20 * SECOND) as SeriesStep.Next).series
        assertEquals(3, s.step)
        assertEquals(SeriesStep.Unlocked, rules.onSolved(s, 59 * SECOND))
    }

    @Test fun `a wrong answer draws a new series and restarts the clock`() {
        val s = (rules.onSolved(rules.newSeries(0), 5 * SECOND) as SeriesStep.Next).series
        val step = rules.onFailed(s, 30 * SECOND) as SeriesStep.Restart
        assertEquals(SeriesStep.Reason.WRONG_ANSWER, step.reason)
        assertEquals(0, step.series.index)
        assertEquals(2, step.series.attempt)
        assertEquals(30 * SECOND, step.series.startedAtMs)
        assertEquals(2, draws)
    }

    @Test fun `the clock running out draws a new series`() {
        val s = rules.newSeries(0)
        assertNull(rules.onTick(s, 59_999))
        val step = rules.onTick(s, 60 * SECOND) as SeriesStep.Restart
        assertEquals(SeriesStep.Reason.TIME_UP, step.reason)
        assertEquals(60 * SECOND, step.series.startedAtMs)
        assertEquals(2, step.series.attempt)
    }

    @Test fun `solving the last puzzle too late does not unlock`() {
        var s = rules.newSeries(0)
        s = (rules.onSolved(s, 10 * SECOND) as SeriesStep.Next).series
        s = (rules.onSolved(s, 20 * SECOND) as SeriesStep.Next).series
        val step = rules.onSolved(s, 61 * SECOND)
        assertTrue(step is SeriesStep.Restart)
        assertEquals(SeriesStep.Reason.TIME_UP, (step as SeriesStep.Restart).reason)
    }

    @Test fun `default rules draw random series of three`() {
        val s = PuzzleRules().newSeries(0)
        assertEquals(3, s.puzzles.map { it.kind }.toSet().size)
    }

    @Test fun `extreme gives 45 seconds for five puzzles`() {
        val s = PuzzleRules(Difficulty.EXTREME).newSeries(0)
        assertEquals(5, s.size)
        assertEquals(45 * SECOND, s.remainingMs(0))
        assertTrue(s.isExpired(45 * SECOND))
        assertEquals(4, PuzzleRules(Difficulty.HARD).newSeries(0).size)
        assertEquals(60 * SECOND, PuzzleRules(Difficulty.HARD).newSeries(0).remainingMs(0))
    }
}
