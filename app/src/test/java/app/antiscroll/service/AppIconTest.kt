package app.antiscroll.service

import android.app.Application
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.antiscroll.R
import app.antiscroll.data.Settings
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** L'icône du lanceur est un cadenas pendant un blocage, et il n'y a toujours qu'une seule icône. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class AppIconTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private var harness: ServiceHarness? = null

    @After fun tearDown() {
        harness?.stop()
        LiveStatus.set { it.copy(appVisible = false) }
    }

    private fun start(settings: Settings) = ServiceHarness(settings).also { harness = it }

    /** Ce que voit le lanceur du téléphone. */
    private fun assertIcon(blocked: Boolean) {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(app.packageName)
        val icons = app.packageManager.queryIntentActivities(intent, 0).map { it.activityInfo.iconResource }
        assertEquals(listOf(if (blocked) R.mipmap.ic_launcher_blocked else R.mipmap.ic_launcher), icons)
    }

    private fun paused(): ServiceHarness {
        val h = start(Settings(sessionMinutes = 5, cooldownMinutes = 5))
        h.shorts(); h.waitSeconds(4 * 60)
        assertIcon(blocked = false)
        h.waitSeconds(65)
        h.home(); h.service.leaveBlockScreen(); h.waitSeconds(2)
        return h
    }

    @Test fun `padlock during a pause then back to normal`() {
        val h = paused()
        assertIcon(blocked = true)
        h.waitSeconds(5 * 60)
        assertIcon(blocked = false)
    }

    @Test @Config(sdk = [30]) fun `older android swaps the icon too`() {
        val h = paused()
        assertIcon(blocked = true)
        h.waitSeconds(5 * 60)
        assertIcon(blocked = false)
    }

    @Test fun `padlock stays until midnight once the daily cap is reached`() {
        val h = start(Settings(sessionMinutes = 60, cooldownMinutes = 5, dailyCapMinutes = 15))
        h.shorts(); h.waitSeconds(15 * 60 + 3)
        h.home(); h.waitSeconds(30 * 60)
        assertIcon(blocked = true)
        h.pass(14 * 3_600_000L); h.waitSeconds(2)
        assertIcon(blocked = false)
    }

    @Test fun `padlock survives a restart of the service`() {
        val h = paused()
        h.restart(); h.waitSeconds(2)
        assertIcon(blocked = true)
    }

    @Test fun `the icon waits while the app is on screen`() {
        val h = paused()
        LiveStatus.set { it.copy(appVisible = true) }
        h.waitSeconds(5 * 60)
        assertIcon(blocked = true)
        LiveStatus.set { it.copy(appVisible = false) }
        h.waitSeconds(2)
        assertIcon(blocked = false)
    }

    @Test fun `turning the service off restores the normal icon`() {
        paused().stop(); harness = null
        assertIcon(blocked = false)
    }

    @Test fun `leaving the app restores the icon when the service is not running`() {
        LiveStatus.set { it.copy(serviceRunning = false) }
        AppIcon(app).show(blocked = true)
        assertIcon(blocked = true)
        AppIcon(app).onAppHidden()
        assertIcon(blocked = false)
    }

    @Test fun `hardcore shows the padlock only when a game must be won`() {
        val h = start(Settings(hardcore = true, puzzleGame = false))
        h.shorts(); h.waitSeconds(3); h.home(); h.waitSeconds(2)
        assertIcon(blocked = false)
        h.change { it.copy(puzzleGame = true) }
        h.shorts(); h.waitSeconds(3); h.home(); h.waitSeconds(2)
        assertIcon(blocked = true)
    }
}
