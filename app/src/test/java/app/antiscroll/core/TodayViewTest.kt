package app.antiscroll.core

import app.antiscroll.core.Limits.Companion.MINUTE
import org.junit.Assert.assertEquals
import org.junit.Test

class TodayViewTest {
    private val today = 100L
    private val yesterday = DayStats(99, mapOf(MonitoredApp.YOUTUBE to 10 * MINUTE), 1)
    private val savedToday = DayStats(today, mapOf(MonitoredApp.INSTAGRAM to 4 * MINUTE), 2)

    @Test fun `live state wins when it is about today`() {
        val live = TrackerState(todayMs = 7 * MINUTE, todayByApp = mapOf(MonitoredApp.INSTAGRAM to 7 * MINUTE), blocksToday = 3, day = today)
        val v = todayView(live, listOf(yesterday, savedToday), today)
        assertEquals(live, v.today)
        assertEquals(7, v.week.size)
        assertEquals(DayStats(today, mapOf(MonitoredApp.INSTAGRAM to 7 * MINUTE), 3), v.week.last())
        assertEquals(yesterday, v.week[5])
    }

    @Test fun `saved stats are shown when the service has no live day`() {
        val live = TrackerState(sessionMs = 2 * MINUTE)
        val v = todayView(live, listOf(yesterday, savedToday), today)
        assertEquals(4 * MINUTE, v.today.todayMs)
        assertEquals(savedToday.byApp, v.today.todayByApp)
        assertEquals(2, v.today.blocksToday)
        assertEquals(2 * MINUTE, v.today.sessionMs)
        assertEquals(savedToday, v.week.last())
    }

    @Test fun `live state from another day is ignored`() {
        val live = TrackerState(todayMs = 9 * MINUTE, todayByApp = mapOf(MonitoredApp.YOUTUBE to 9 * MINUTE), day = 99)
        val v = todayView(live, emptyList(), today)
        assertEquals(0L, v.today.todayMs)
        assertEquals(DayStats(today), v.week.last())
    }
}
