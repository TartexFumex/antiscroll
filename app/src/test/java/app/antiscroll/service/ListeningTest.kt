package app.antiscroll.service

import android.view.accessibility.AccessibilityEvent.TYPE_VIEW_SCROLLED
import android.view.accessibility.AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
import android.view.accessibility.AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.antiscroll.core.Detection
import app.antiscroll.core.MonitoredApp
import app.antiscroll.data.Settings
import app.antiscroll.service.ServiceHarness.Companion.YOUTUBE
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Batterie : hors des applis surveillées, le service ne demande que les changements de fenêtre. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class ListeningTest {
    private val all = TYPE_WINDOW_STATE_CHANGED or TYPE_WINDOW_CONTENT_CHANGED or TYPE_VIEW_SCROLLED
    private lateinit var h: ServiceHarness

    @After fun tearDown() { h.stop() }

    private fun quiet() {
        h = ServiceHarness(Settings())
        h.home(); h.waitSeconds(6)
        assertEquals(TYPE_WINDOW_STATE_CHANGED, h.service.eventTypes)
    }

    @Test fun `quiet elsewhere, everything again in a monitored app`() {
        quiet()
        h.open("com.android.chrome", "url_bar"); h.waitSeconds(6)
        assertEquals(TYPE_WINDOW_STATE_CHANGED, h.service.eventTypes)
        h.youtube()
        assertEquals(all, h.service.eventTypes)
        h.waitSeconds(60)
        assertEquals(all, h.service.eventTypes)
    }

    @Test fun `shorts shown while switching are found by the extra read`() {
        quiet()
        h.youtube()
        h.screen(YOUTUBE, FakeView("reel_recycler")) // sans événement
        h.waitSeconds(1)
        assertEquals(Detection.ShortFeed(MonitoredApp.YOUTUBE), LiveStatus.live.value.detection)
    }

    @Test fun `a wrong active screen while the app opens does not silence it`() {
        quiet()
        // Samsung : l'appli s'annonce, mais l'écran actif est encore l'accueil.
        h.event(TYPE_WINDOW_STATE_CHANGED, YOUTUBE)
        h.event(TYPE_WINDOW_STATE_CHANGED, ServiceHarness.LAUNCHER)
        h.waitSeconds(2)
        h.screen(YOUTUBE, FakeView("reel_recycler"))
        h.waitSeconds(5)
        h.event(TYPE_WINDOW_CONTENT_CHANGED, YOUTUBE)
        assertEquals(Detection.ShortFeed(MonitoredApp.YOUTUBE), LiveStatus.live.value.detection)
    }

    @Test fun `split screen and notifications keep everything on`() {
        h = ServiceHarness(Settings())
        h.youtube(); h.waitSeconds(1)
        h.open("com.android.systemui", "shade"); h.waitSeconds(10)
        assertEquals(-1, h.service.eventTypes) // jamais réduit
        h.service.monitoredVisible = true
        h.open("com.android.chrome", "url_bar"); h.waitSeconds(10)
        assertEquals(-1, h.service.eventTypes)
    }
}
