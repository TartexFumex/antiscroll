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
        (0 until 3).forEach { i -> assertEquals(PuzzleKind.entries.size, series.map { it[i].kind }.toSet().size) }
    }

    @Test fun `a series only draws the chosen games`() {
        val chosen = setOf(PuzzleKind.ARITHMETIC, PuzzleKind.FLAGS, PuzzleKind.ANAGRAM)
        seeds.forEach { seed ->
            val s = PuzzleFactory(Random(seed), Difficulty.EASY).series(kinds = chosen)
            assertEquals(chosen, s.map { it.kind }.toSet())
        }
    }

    @Test fun `with fewer games than the series size games come back but never twice in a row`() {
        val chosen = setOf(PuzzleKind.MEMORY, PuzzleKind.WORLD_MAP)
        seeds.forEach { seed ->
            val kinds = PuzzleFactory(Random(seed), Difficulty.EXTREME).series(kinds = chosen).map { it.kind }
            assertEquals(5, kinds.size)
            assertTrue(kinds.all { it in chosen })
            assertTrue("pas deux fois de suite : $kinds", kinds.zipWithNext().none { (a, b) -> a == b })
        }
        val only = PuzzleFactory(Random(1), Difficulty.HARD).series(kinds = setOf(PuzzleKind.ARITHMETIC))
        assertEquals(List(4) { PuzzleKind.ARITHMETIC }, only.map { it.kind })
    }

    @Test fun `no chosen game falls back to all games`() {
        val s = PuzzleFactory(Random(3)).series(kinds = emptySet())
        assertEquals(3, s.map { it.kind }.toSet().size)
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
        val alternating = diffs.filterIndexed { i, _ -> i % 2 == 0 }.toSet().size == 1 &&
            diffs.filterIndexed { i, _ -> i % 2 == 1 }.toSet().size == 1
        val doublePlus = t.zipWithNext { a, b -> b - 2 * a }.toSet().size == 1
        return arithmetic || geometric || squares || fibonacci || alternating || doublePlus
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
            assertEquals((1..12).toList(), p.layout.map { it.toInt() }.sorted())
        }
        val p = NumberOrder(listOf(3, 1, 2))
        assertTrue(p.isCorrectTap(done = 0, tapped = "1"))
        assertFalse(p.isCorrectTap(done = 0, tapped = "2"))
        assertTrue(p.isCorrectTap(done = 2, tapped = "3"))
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

    @Test fun `each anagram level has 100 distinct words of the right length`() {
        val expected = mapOf(Difficulty.EASY to 5..7, Difficulty.HARD to 8..8, Difficulty.EXTREME to 9..10)
        expected.forEach { (d, lengths) ->
            val words = PuzzleFactory.wordsFor(d)
            assertEquals("$d", 100, words.size)
            assertEquals("$d : doublons ${words.groupBy { it }.filter { it.value.size > 1 }.keys}", words.size, words.toSet().size)
            words.forEach { w ->
                assertTrue("$d : $w", w.length in lengths)
                assertTrue("$d : $w", w.all { it in 'A'..'Z' })
                assertTrue("$d : $w n'a aucun mélange possible", w.toSet().size > 1)
            }
            // Deux mots d'une même liste ne doivent pas être l'anagramme l'un de l'autre.
            val byLetters = words.groupBy { it.toList().sorted() }.filter { it.value.size > 1 }
            assertTrue("$d : anagrammes ${byLetters.values}", byLetters.isEmpty())
        }
    }

    @Test fun `same seed gives the same series`() {
        assertEquals(PuzzleFactory(Random(42)).series(), PuzzleFactory(Random(42)).series())
    }

    /* ---------- Niveaux ---------- */

    private fun factory(seed: Int, d: Difficulty) = PuzzleFactory(Random(seed), d)

    @Test fun `series size grows with the level and kinds stay distinct`() {
        mapOf(Difficulty.EASY to 3, Difficulty.HARD to 4, Difficulty.EXTREME to 5).forEach { (d, n) ->
            seeds.forEach { seed ->
                val s = factory(seed, d).series()
                assertEquals(n, s.size)
                assertEquals(n, s.map { it.kind }.toSet().size)
            }
        }
    }

    @Test fun `hard calculations use three digits or two digits times one`() {
        seeds.forEach { seed ->
            val p = factory(seed, Difficulty.HARD).arithmetic()
            assertEquals(null, p.op2)
            when (p.op) {
                Arithmetic.Op.TIMES -> { assertTrue(p.a in 13..99); assertTrue(p.b in 3..9) }
                else -> { assertTrue(p.a >= 120); assertTrue(p.b >= 110) }
            }
            assertTrue(p.answer > 0)
            assertTrue("4 chiffres au plus au pavé", p.answer < 10_000)
            assertTrue(p.check(p.answer.toString()))
        }
    }

    @Test fun `extreme calculations chain two operations with priority`() {
        seeds.forEach { seed ->
            val p = factory(seed, Difficulty.EXTREME).arithmetic()
            val op2 = p.op2!!
            assertTrue(p.op == Arithmetic.Op.TIMES || op2 == Arithmetic.Op.TIMES)
            assertTrue(p.answer > 0)
            assertTrue(p.answer < 10_000)
            assertTrue(p.check(p.answer.toString()))
        }
        assertEquals(31, Arithmetic(10, Arithmetic.Op.PLUS, 3, Arithmetic.Op.TIMES, 7).answer)
        assertEquals("10 + 3 × 7", Arithmetic(10, Arithmetic.Op.PLUS, 3, Arithmetic.Op.TIMES, 7).question)
        assertEquals(97, Arithmetic(12, Arithmetic.Op.TIMES, 9, Arithmetic.Op.MINUS, 11).answer)
        assertEquals(150, Arithmetic(15, Arithmetic.Op.TIMES, 7, Arithmetic.Op.PLUS, 45).answer)
    }

    @Test fun `hard and extreme sequences are typed, with more rules`() {
        listOf(Difficulty.HARD, Difficulty.EXTREME).forEach { d ->
            val lengths = mutableSetOf<Int>()
            seeds.forEach { seed ->
                val p = factory(seed, d).sequence()
                assertTrue(p.freeInput)
                assertTrue(p.answer in 1..9999)
                assertTrue(p.check(p.answer.toString()))
                assertFalse(p.check((p.answer + 1).toString()))
                assertTrue("${p.terms} → ${p.answer}", followsARule(p.terms + p.answer))
                lengths += p.terms.size
            }
            assertEquals("les nouvelles règles sortent aussi", setOf(4, 5), lengths)
        }
        assertFalse(factory(1, Difficulty.EASY).sequence().freeInput)
    }

    @Test fun `memory grid and lit cells grow with the level`() {
        mapOf(Difficulty.EASY to (3 to 4), Difficulty.HARD to (4 to 6), Difficulty.EXTREME to (5 to 8)).forEach { (d, v) ->
            val (cols, lit) = v
            seeds.forEach { seed ->
                val p = factory(seed, d).memory()
                assertEquals(cols, p.columns)
                assertEquals(cols * cols, p.cells)
                assertEquals(lit, p.lit.size)
                assertTrue(p.lit.all { it in 0 until p.cells })
            }
        }
        assertTrue(Difficulty.EXTREME.memoryShowMs < Difficulty.HARD.memoryShowMs)
        assertTrue(Difficulty.HARD.memoryShowMs < Difficulty.EASY.memoryShowMs)
    }

    @Test fun `number order goes to 20, then alternates numbers and letters`() {
        seeds.forEach { seed ->
            val hard = factory(seed, Difficulty.HARD).numberOrder()
            assertEquals((1..20).map { it.toString() }, hard.order)
            assertEquals(hard.order.sorted(), hard.layout.sorted())
            val extreme = factory(seed, Difficulty.EXTREME).numberOrder()
            assertEquals(listOf("1", "A", "2", "B", "3", "C", "4", "D", "5", "E", "6", "F", "7", "G", "8", "H"), extreme.order)
            assertEquals(extreme.order.sorted(), extreme.layout.sorted())
        }
        val p = factory(1, Difficulty.EXTREME).numberOrder()
        assertTrue(p.isCorrectTap(1, "A"))
        assertFalse(p.isCorrectTap(1, "2"))
    }

    @Test fun `anagram words get longer with the level`() {
        PuzzleFactory.WORDS_HARD.forEach { assertEquals(it, 8, it.length) }
        PuzzleFactory.WORDS_EXTREME.forEach { assertTrue(it, it.length in 9..10) }
        (PuzzleFactory.WORDS_HARD + PuzzleFactory.WORDS_EXTREME).forEach { w -> assertTrue(w, w.all { it in 'A'..'Z' }) }
        seeds.forEach { seed ->
            val p = factory(seed, Difficulty.EXTREME).anagram()
            assertTrue(p.word in PuzzleFactory.WORDS_EXTREME)
            assertNotEquals(p.word, String(p.letters.toCharArray()))
        }
    }

    @Test fun `difficulty is read back by name, easy by default`() {
        assertEquals(Difficulty.EXTREME, Difficulty.fromName("EXTREME"))
        assertEquals(Difficulty.EASY, Difficulty.fromName(null))
        assertEquals(Difficulty.EASY, Difficulty.fromName("inconnu"))
    }
}
