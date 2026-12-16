package app.antiscroll.core.puzzle

import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pays et drapeaux, planisphère : tirages justes à chaque niveau, et données embarquées complètes. */
class GeoPuzzlesTest {
    private val seeds = 0 until 300
    private fun factory(seed: Int, d: Difficulty) = PuzzleFactory(Random(seed), d)
    private val assets = File("src/main/assets")

    @Test fun `country list has unique codes and names`() {
        assertEquals(Countries.ALL.size, Countries.ALL.map { it.code }.toSet().size)
        assertEquals(Countries.ALL.size, Countries.ALL.map { it.name }.toSet().size)
    }

    @Test fun `every country has a flag, a map shape and a center`() {
        val map = WorldMap.parse(File(assets, "world.txt").readText())
        Countries.ALL.forEach { c ->
            assertTrue("drapeau ${c.code}", File(assets, "flags/${c.code.lowercase()}.webp").isFile)
            assertNotNull("carte ${c.code}", map.shape(c.code))
        }
    }

    @Test fun `flag match pairs every country with its own flag, shuffled`() {
        Difficulty.entries.forEach { d ->
            seeds.forEach { seed ->
                val p = factory(seed, d).flagMatch()
                assertEquals(d.flagPairs, p.size)
                assertEquals(p.countries.toSet(), p.flags.toSet())
                assertNotEquals(p.countries, p.flags)
                p.countries.forEach { c -> assertEquals(1, p.flags.count { p.isMatch(c, it) }) }
            }
        }
    }

    @Test fun `world map asks streak countries with the right answer among options`() {
        Difficulty.entries.forEach { d ->
            seeds.forEach { seed ->
                val p = factory(seed, d).worldMap()
                assertEquals(d.mapStreak, p.streak)
                assertEquals("pays tous différents", p.streak, p.rounds.map { it.target }.toSet().size)
                p.rounds.forEach { r ->
                    assertEquals(d.mapOptions, r.options.toSet().size)
                    assertTrue(r.target in r.options)
                    assertTrue(r.check(r.target))
                    r.options.filter { it != r.target }.forEach { assertFalse(r.check(it)) }
                }
            }
        }
    }

    @Test fun `harder levels ask more`() {
        assertTrue(Difficulty.EASY.mapStreak < Difficulty.HARD.mapStreak)
        assertTrue(Difficulty.HARD.mapStreak < Difficulty.EXTREME.mapStreak)
        assertTrue(Difficulty.EASY.flagPairs < Difficulty.EXTREME.flagPairs)
    }

    /**
     * Chaque pays a la même chance de sortir, à chaque niveau, sans présélection (demande de
     * Matthieu). On compte les apparitions sur de nombreux tirages : chaque pays doit être proche
     * de la moyenne (écart < 15 %, soit plus de 5 écarts-types : le test ne peut pas échouer par hasard).
     */
    private fun assertUniform(what: String, draws: List<Country>) {
        val counts = draws.groupingBy { it.code }.eachCount()
        assertEquals("$what : tous les pays sortent", Countries.ALL.map { it.code }.toSet(), counts.keys)
        val mean = draws.size.toDouble() / Countries.ALL.size
        counts.forEach { (code, n) ->
            assertTrue("$what : $code sort $n fois, moyenne ${mean.toInt()}", kotlin.math.abs(n - mean) < 0.15 * mean)
        }
    }

    @Test fun `every country is equally likely in flags`() {
        Difficulty.entries.forEach { d ->
            val f = PuzzleFactory(Random(42), d)
            assertUniform("drapeaux ${d.label}", List(240_000 / d.flagPairs) { f.flagMatch().countries }.flatten())
        }
    }

    @Test fun `every country is equally likely on the map, as target and as option`() {
        Difficulty.entries.forEach { d ->
            val f = PuzzleFactory(Random(7), d)
            val rounds = List(240_000 / d.mapStreak) { f.worldMap().rounds }.flatten()
            assertUniform("carte ${d.label}", rounds.map { it.target })
            assertUniform("propositions ${d.label}", rounds.flatMap { it.options - it.target }.take(240_000))
        }
    }

    @Test fun `small countries are zoomed on, big ones show the whole world`() {
        val map = WorldMap.parse(File(assets, "world.txt").readText())
        assertEquals(map.width.toFloat(), map.viewport("RU").third)
        val (left, top, w) = map.viewport("LU")
        assertTrue(w < map.width)
        val lu = map.shape("LU")!!
        assertTrue(lu.cx in left.toInt()..(left + w).toInt())
        assertTrue(lu.cy in top.toInt()..(top + w * map.height / map.width).toInt())
    }

    @Test fun `extreme series can hold all seven kinds over many draws`() {
        val kinds = seeds.flatMap { factory(it, Difficulty.EXTREME).series() }.map { it.kind }.toSet()
        assertEquals(PuzzleKind.entries.toSet(), kinds)
    }
}
