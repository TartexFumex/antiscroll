package app.antiscroll.core.puzzle

import app.antiscroll.core.formatReaction
import app.antiscroll.ui.LIGHT_IGNORE_MS
import app.antiscroll.ui.LIGHT_LEAD_MS
import app.antiscroll.ui.LIGHT_RESULT_MS
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Feu vert : tirages conformes au niveau, et partie assez courte pour le temps de la série. */
class GreenLightTest {
    private fun draws(d: Difficulty) = (0 until 300).map { PuzzleFactory(Random(it), d).greenLight() }

    @Test fun `each level has its greens, traps and delays, and ends on green`() {
        Difficulty.entries.forEach { d ->
            draws(d).forEach { p ->
                assertEquals(d.lightGreens, p.greens)
                assertEquals(d.lightTraps.toSet(), p.traps.toSet())
                assertEquals(d.lightGreens + d.lightTraps.size, p.signals.size)
                assertEquals(Light.GREEN, p.signals.last().light)
                assertEquals(d.lightWindowMs, p.windowMs)
                p.signals.forEach { assertTrue(it.delayMs in d.lightDelayMs && it.delayMs > LIGHT_IGNORE_MS) }
            }
        }
    }

    @Test fun `easy has no trap, the order of traps varies`() {
        assertTrue(draws(Difficulty.EASY).all { it.traps.isEmpty() })
        assertTrue(draws(Difficulty.EXTREME).map { p -> p.signals.map { it.light } }.toSet().size > 10)
    }

    @Test fun `the longest possible game takes under a third of the series time`() {
        Difficulty.entries.forEach { d ->
            val signals = d.lightGreens + d.lightTraps.size
            val longest = LIGHT_LEAD_MS + signals * (d.lightDelayMs.last + d.lightWindowMs) + LIGHT_RESULT_MS
            assertTrue("${d.label} : $longest ms", longest <= d.timeLimitMs * 30 / 100)
        }
    }

    @Test fun `reaction time reads in hundredths`() {
        assertEquals("0,32 s", formatReaction(318))
        assertEquals("0,05 s", formatReaction(50))
        assertEquals("0,80 s", formatReaction(800))
        assertEquals("1,00 s", formatReaction(999))
    }
}
