package app.antiscroll.service

import android.app.Application
import android.content.Context
import android.media.AudioManager
import android.os.PowerManager
import android.view.accessibility.AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.antiscroll.data.Settings
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Appel entrant, autre appli par-dessus, écran éteint. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class PhoneInterruptionsTest {
    private lateinit var h: ServiceHarness
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val audio = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val power = app.getSystemService(Context.POWER_SERVICE) as PowerManager
    private val live get() = LiveStatus.live.value

    @After fun tearDown() { h.stop() }

    private fun blocked() {
        h = ServiceHarness(Settings(sessionMinutes = 5, cooldownMinutes = 30))
        h.shorts(); h.waitSeconds(5 * 60 + 3)
        h.home(); h.waitSeconds(3)
        assertTrue(h.service.isBlockShowing)
    }

    @Test fun `a ringing call removes the block screen but not the block`() {
        blocked()
        audio.mode = AudioManager.MODE_RINGTONE
        h.waitSeconds(1)
        assertFalse(h.service.isBlockShowing)
        audio.mode = AudioManager.MODE_NORMAL
        h.shorts(); h.waitSeconds(2)
        assertTrue(h.service.isBlockShowing)
    }

    @Test fun `a ringing call removes the puzzle and the app stays locked`() {
        h = ServiceHarness(Settings(hardcore = true, puzzleGame = true))
        h.shorts(); h.waitSeconds(1); h.home(); h.waitSeconds(2)
        h.youtube()
        assertTrue(h.service.isPuzzleShowing)
        audio.mode = AudioManager.MODE_RINGTONE
        h.waitSeconds(1)
        assertFalse(h.service.isPuzzleShowing)
        audio.mode = AudioManager.MODE_NORMAL
        h.home(); h.waitSeconds(1); h.youtube()
        assertTrue(h.service.isPuzzleShowing)
    }

    @Test fun `another full screen app removes the block screen, small windows do not`() {
        blocked()
        h.event(TYPE_WINDOW_STATE_CHANGED, "com.samsung.android.honeyboard") { isFullScreen = false }
        h.event(TYPE_WINDOW_STATE_CHANGED, "com.android.systemui") { isFullScreen = true }
        assertTrue(h.service.isBlockShowing)
        h.event(TYPE_WINDOW_STATE_CHANGED, "com.samsung.android.incallui") { isFullScreen = true }
        assertFalse(h.service.isBlockShowing)
    }

    @Test fun `time stops with the screen off and resumes after`() {
        h = ServiceHarness(Settings())
        h.shorts(); h.waitSeconds(60)
        shadowOf(power).turnScreenOn(false)
        h.waitSeconds(10 * 60)
        assertTrue(live.tracker.todayMs in 58_000L..60_000L)
        shadowOf(power).turnScreenOn(true)
        h.waitSeconds(30)
        assertTrue(live.tracker.todayMs in 86_000L..90_000L)
        assertEquals(0, live.tracker.blocksToday)
    }
}
