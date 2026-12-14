package app.antiscroll.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EjectSequencerTest {
    private val sequence = listOf(TimedStep(0, GlobalStep.BACK), TimedStep(400, GlobalStep.HOME))

    @Test fun `back comes before home so the video stops instead of going picture in picture`() {
        val steps = EjectSequencer().onEject(0, entered = true)
        assertEquals(sequence, steps)
        assertEquals(GlobalStep.BACK, steps.first().step)
        assertTrue(steps.last().delayMs > steps.first().delayMs)
    }

    @Test fun `no new sequence while the previous one is still running`() {
        val s = EjectSequencer()
        s.onEject(0, entered = true)
        assertTrue(s.onEject(1_000, entered = false).isEmpty())
        assertEquals(sequence, s.onEject(1_500, entered = false))
    }

    @Test fun `a new opening always starts a sequence`() {
        val s = EjectSequencer()
        s.onEject(0, entered = true)
        assertEquals(sequence, s.onEject(200, entered = true))
    }
}
