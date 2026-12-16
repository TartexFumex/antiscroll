package app.antiscroll.core

import app.antiscroll.core.Limits.Companion.MINUTE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DayStatsTest {
    private val d = DayStats(20435, mapOf(MonitoredApp.YOUTUBE to 21 * MINUTE, MonitoredApp.INSTAGRAM to 17 * MINUTE), 3)

    @Test fun `encode and decode round trip`() {
        assertEquals(d, DayStats.decode(DayStats.encode(d)))
        assertEquals(DayStats(1), DayStats.decode(DayStats.encode(DayStats(1))))
    }

    @Test fun `mini game bonus is stored and old entries still read`() {
        val withBonus = d.copy(bonusMs = 3 * MINUTE)
        assertEquals("20435|YOUTUBE=1260000,INSTAGRAM=1020000|3|180000", DayStats.encode(withBonus))
        assertEquals(withBonus, DayStats.decode(DayStats.encode(withBonus)))
        // Format d'avant les mini-jeux : inchangé quand il n'y a pas de bonus.
        assertEquals("20435|YOUTUBE=1260000,INSTAGRAM=1020000|3", DayStats.encode(d))
        assertEquals(d, DayStats.decode("20435|YOUTUBE=1260000,INSTAGRAM=1020000|3"))
    }

    @Test fun `total sums apps`() = assertEquals(38 * MINUTE, d.totalMs)

    @Test fun `corrupt entries are skipped`() {
        assertNull(DayStats.decode("garbage"))
        assertNull(DayStats.decode("x|YOUTUBE=1|0"))
        assertEquals(DayStats(3, mapOf(MonitoredApp.YOUTUBE to 5)), DayStats.decode("3|YOUTUBE=5,SNAPCHAT=9,INSTAGRAM=oops|0"))
    }

    @Test fun `last seven days fills gaps in order`() {
        val week = lastSevenDays(listOf(DayStats(100, blocks = 1), DayStats(95), DayStats(80)), today = 100)
        assertEquals((94L..100L).toList(), week.map { it.epochDay })
        assertEquals(1, week.last().blocks)
        assertEquals(0, week.first().blocks)
    }

    @Test fun `history is pruned to 30 days`() {
        val all = (1L..50L).map { DayStats(it) }
        val kept = pruneHistory(all, today = 50)
        assertEquals(30, kept.size)
        assertEquals(21L, kept.first().epochDay)
    }
}
