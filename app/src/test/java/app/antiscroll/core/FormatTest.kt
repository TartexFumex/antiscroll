package app.antiscroll.core

import org.junit.Assert.assertEquals
import org.junit.Test

class FormatTest {
    @Test fun countdown() {
        assertEquals("5:00", formatCountdown(300_000))
        assertEquals("5:05", formatCountdown(304_200))
        assertEquals("0:01", formatCountdown(1))
        assertEquals("0:00", formatCountdown(-50))
    }

    @Test fun minutes() {
        assertEquals("38 min", formatMinutes(38 * 60_000 + 59_000))
        assertEquals("0 min", formatMinutes(-1))
    }
}

class MessagesTest {
    @Test fun `warning names the feed`() {
        assertEquals("Plus que 4 min de Reels avant la pause.", warningText(4 * 60_000, MonitoredApp.INSTAGRAM))
        assertEquals("Plus que 1 min de Shorts avant la pause.", warningText(10_000, MonitoredApp.YOUTUBE))
    }

    @Test fun `block subtitle names the feed`() {
        assertEquals("20 min de Reels aujourd'hui.", blockSubtitle(20 * 60_000, MonitoredApp.INSTAGRAM))
    }

    @Test fun `short durations for settings`() {
        assertEquals("30 s", formatShortDuration(30))
        assertEquals("2 min", formatShortDuration(120))
        assertEquals("1 min 30", formatShortDuration(90))
    }
}
