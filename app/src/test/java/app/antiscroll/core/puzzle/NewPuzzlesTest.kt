package app.antiscroll.core.puzzle

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Capitales, Chronologie, Stroop des couleurs : tirages justes à chaque niveau, données complètes. */
class NewPuzzlesTest {
    private val seeds = 0 until 300
    private fun factory(seed: Int, d: Difficulty) = PuzzleFactory(Random(seed), d)

    @Test fun `every country has a capital, all different`() {
        Countries.ALL.forEach { assertTrue("capitale ${it.code}", Capitals.has(it.code)) }
        assertEquals(Countries.ALL.size, Countries.ALL.map { Capitals.of(it.code) }.toSet().size)
    }

    @Test fun `capitals asks streak countries with the right capital among options`() {
        Difficulty.entries.forEach { d ->
            seeds.forEach { seed ->
                val p = factory(seed, d).capitals()
                assertEquals(d.capitalStreak, p.streak)
                assertEquals(p.streak, p.rounds.map { it.country }.toSet().size)
                p.rounds.forEach { r ->
                    assertEquals(d.capitalOptions, r.options.toSet().size)
                    assertTrue(r.country in r.options)
                    assertTrue(r.check(r.country))
                    r.options.filter { it != r.country }.forEach { assertFalse(r.check(it)) }
                }
            }
        }
    }

    /** Choix de Matthieu : aucun tri des pays par niveau, chacun peut sortir à chaque niveau. */
    @Test fun `every country can come up at every level`() {
        Difficulty.entries.forEach { d ->
            val seen = (0 until 3000).flatMap { factory(it, d).capitals().rounds.map { r -> r.country.code } }.toSet()
            assertEquals(d.label, Countries.ALL.map { it.code }.toSet(), seen)
        }
    }

    @Test fun `historic events have unique years and labels`() {
        assertEquals(HistoricEvents.ALL.size, HistoricEvents.ALL.map { it.year }.toSet().size)
        assertEquals(HistoricEvents.ALL.size, HistoricEvents.ALL.map { it.label }.toSet().size)
        assertTrue(HistoricEvents.ALL.size >= 80)
    }

    @Test fun `chronology picks spaced events, never already in order`() {
        Difficulty.entries.forEach { d ->
            seeds.forEach { seed ->
                val p = factory(seed, d).chronology()
                assertEquals(d.chronologyEvents, p.count)
                assertNotEquals(p.order, p.layout)
                p.order.zipWithNext().forEach { (a, b) -> assertTrue("écart ${a.year}/${b.year}", b.year - a.year >= d.chronologyGapYears) }
                p.order.forEachIndexed { i, e -> assertTrue(p.isCorrectTap(i, e)) }
                assertFalse(p.isCorrectTap(0, p.order.last()))
            }
        }
    }

    @Test fun `stroop ink never matches the word, and never repeats`() {
        Difficulty.entries.forEach { d ->
            seeds.forEach { seed ->
                val p = factory(seed, d).stroop()
                assertEquals(d.stroopRounds, p.streak)
                assertEquals(d.stroopColors, p.choices.toSet().size)
                assertEquals(d.stroopButtons, p.buttons)
                p.rounds.forEach { r ->
                    assertNotEquals(r.word, r.ink)
                    assertTrue(r.ink in p.choices && r.word in p.choices)
                    assertTrue(r.check(r.ink))
                    assertFalse(r.check(r.word))
                }
                p.rounds.zipWithNext().forEach { (a, b) -> assertNotEquals(a.ink, b.ink) }
                if (d.stroopButtons == StroopButtons.MISLEADING_NAMES) {
                    p.choices.indices.forEach { assertNotEquals(p.choices[it], p.labelInks[it]) }
                }
            }
        }
    }

    @Test fun `harder levels ask more`() {
        val (e, h, x) = Difficulty.entries
        assertTrue(e.capitalStreak < h.capitalStreak && h.capitalStreak < x.capitalStreak)
        assertTrue(e.chronologyEvents < h.chronologyEvents && h.chronologyEvents < x.chronologyEvents)
        assertTrue(e.stroopRounds < h.stroopRounds && h.stroopRounds < x.stroopRounds)
    }
}
