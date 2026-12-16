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
        assertTrue(Countries.ALL.all { it.tier in 1..3 })
        Difficulty.entries.forEach { d -> assertTrue(Countries.forDifficulty(d).size >= 40) }
    }

    @Test fun `every country has a flag, a map shape and a center`() {
        val map = WorldMap.parse(File(assets, "world.txt").readText())
        Countries.ALL.forEach { c ->
            assertTrue("drapeau ${c.code}", File(assets, "flags/${c.code.lowercase()}.webp").isFile)
            assertNotNull("carte ${c.code}", map.shape(c.code))
            assertNotNull("centre ${c.code}", Countries.CENTERS[c.code])
        }
    }

    @Test fun `flag match pairs every country with its own flag, shuffled`() {
        Difficulty.entries.forEach { d ->
            seeds.forEach { seed ->
                val p = factory(seed, d).flagMatch()
                assertEquals(d.flagPairs, p.size)
                assertEquals(p.countries.toSet(), p.flags.toSet())
                assertNotEquals(p.countries, p.flags)
                assertTrue(p.countries.all { it in Countries.forDifficulty(d) })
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
                    assertTrue(r.target in Countries.forDifficulty(d))
                    assertTrue(r.check(r.target))
                    r.options.filter { it != r.target }.forEach { assertFalse(r.check(it)) }
                }
            }
        }
    }

    @Test fun `harder levels ask more and use neighbours as decoys`() {
        assertTrue(Difficulty.EASY.mapStreak < Difficulty.HARD.mapStreak)
        assertTrue(Difficulty.HARD.mapStreak < Difficulty.EXTREME.mapStreak)
        assertTrue(Difficulty.EASY.flagPairs < Difficulty.EXTREME.flagPairs)
        val france = Countries.byCode("FR")!!
        val near = Countries.nearest(france, Countries.ALL).take(5).map { it.code }
        assertTrue(near.toString(), "BE" in near || "CH" in near || "LU" in near)
        assertTrue(Countries.forDifficulty(Difficulty.EXTREME).none { it.tier == 1 })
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
