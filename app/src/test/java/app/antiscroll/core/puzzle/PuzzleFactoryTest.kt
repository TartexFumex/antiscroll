package app.antiscroll.core.puzzle

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Chaque casse-tête généré doit être faisable et sa vérification juste, quel que soit le tirage. */
class PuzzleFactoryTest {
    private val seeds = 0 until 500

    @Test fun `a series has three puzzles of different kinds`() {
        seeds.forEach { seed ->
            val s = PuzzleFactory(Random(seed)).series()
            assertEquals(3, s.size)
            assertEquals(3, s.map { it.kind }.toSet().size)
        }
    }

    @Test fun `series are random and every kind comes up`() {
        val series = seeds.map { PuzzleFactory(Random(it)).series() }
        assertEquals(PuzzleKind.entries.toSet(), series.flatten().map { it.kind }.toSet())
        assertTrue("les séries doivent varier", series.map { s -> s.map { it.kind } }.toSet().size > 20)
        // Toutes les positions accueillent tous les types.
        (0 until 3).forEach { i -> assertEquals(5, series.map { it[i].kind }.toSet().size) }
    }

    @Test fun `arithmetic answers are right and stay small and positive`() {
        val ops = mutableSetOf<Arithmetic.Op>()
        seeds.forEach { seed ->
            val p = PuzzleFactory(Random(seed)).arithmetic()
            ops += p.op
            val expected = when (p.op) {
                Arithmetic.Op.PLUS -> p.a + p.b
                Arithmetic.Op.MINUS -> p.a - p.b
                Arithmetic.Op.TIMES -> p.a * p.b
            }
            assertEquals(expected, p.answer)
            assertTrue(p.answer in 1..200)
            assertTrue(p.check(p.answer.toString()))
            assertTrue(p.check(" ${p.answer} "))
            assertFalse(p.check((p.answer + 1).toString()))
            assertFalse(p.check(""))
        }
        assertEquals(Arithmetic.Op.entries.toSet(), ops)
    }

    @Test fun `arithmetic question shows the operation`() {
        assertEquals("47 + 38", Arithmetic(47, Arithmetic.Op.PLUS, 38).question)
        assertEquals(85, Arithmetic(47, Arithmetic.Op.PLUS, 38).answer)
        assertEquals(42, Arithmetic(7, Arithmetic.Op.TIMES, 6).answer)
        assertEquals(19, Arithmetic(50, Arithmetic.Op.MINUS, 31).answer)
    }

    @Test fun `sequences offer four distinct positive options including the answer`() {
        seeds.forEach { seed ->
            val p = PuzzleFactory(Random(seed)).sequence()
            assertEquals(4, p.terms.size)
            assertEquals(4, p.options.size)
            assertEquals(4, p.options.toSet().size)
            assertTrue(p.answer in p.options)
            assertTrue(p.options.all { it > 0 })
            assertTrue(p.check(p.answer))
            p.options.filter { it != p.answer }.forEach { assertFalse(p.check(it)) }
            assertTrue("la suite doit suivre une des règles : ${p.terms} → ${p.answer}", followsARule(p.terms + p.answer))
        }
    }

    private fun followsARule(t: List<Int>): Boolean {
        val diffs = t.zipWithNext { a, b -> b - a }
        val arithmetic = diffs.toSet().size == 1
        val geometric = t.zipWithNext().all { (a, b) -> b % a == 0 } && t.zipWithNext { a, b -> b / a }.toSet().size == 1
        val squares = t.all { v -> (1..20).any { it * it == v } } && diffs.zipWithNext { a, b -> b - a }.toSet() == setOf(2)
        val fibonacci = (2 until t.size).all { t[it] == t[it - 1] + t[it - 2] }
        return arithmetic || geometric || squares || fibonacci
    }

    @Test fun `memory lights four distinct cells of the 3x3 grid`() {
        seeds.forEach { seed ->
            val p = PuzzleFactory(Random(seed)).memory()
            assertEquals(4, p.lit.size)
            assertTrue(p.lit.all { it in 0 until 9 })
            assertTrue(p.isComplete(p.lit))
            assertFalse(p.isComplete(p.lit.drop(1).toSet()))
            (0 until 9).forEach { assertEquals(it in p.lit, p.isCorrectTap(it)) }
        }
    }

    @Test fun `number order is a shuffle of 1 to 12`() {
        seeds.forEach { seed ->
            val p = PuzzleFactory(Random(seed)).numberOrder()
            assertEquals((1..12).toList(), p.layout.sorted())
        }
        val p = NumberOrder(listOf(3, 1, 2))
        assertTrue(p.isCorrectTap(done = 0, tapped = 1))
        assertFalse(p.isCorrectTap(done = 0, tapped = 2))
        assertTrue(p.isCorrectTap(done = 2, tapped = 3))
    }

    @Test fun `anagram letters are the word, never already in order`() {
        seeds.forEach { seed ->
            val p = PuzzleFactory(Random(seed)).anagram()
            assertTrue(p.word in PuzzleFactory.WORDS)
            assertEquals(p.word.toList().sorted(), p.letters.sorted())
            assertNotEquals(p.word, String(p.letters.toCharArray()))
            assertTrue(p.check(p.word))
            assertTrue(p.check(p.word.lowercase()))
            assertFalse(p.check(String(p.letters.toCharArray())))
        }
    }

    @Test fun `words have no accents`() {
        PuzzleFactory.WORDS.forEach { w -> assertTrue(w, w.all { it in 'A'..'Z' }) }
    }

    @Test fun `same seed gives the same series`() {
        assertEquals(PuzzleFactory(Random(42)).series(), PuzzleFactory(Random(42)).series())
    }
}
