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
