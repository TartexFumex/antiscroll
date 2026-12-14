package app.antiscroll.core

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class UpdateControllerTest {
    private val latest = ReleaseInfo("0.1.7", "https://github.com/x/antiscroll-0.1.7.apk", 100)
    private val apk = File("antiscroll-0.1.7.apk")

    private class FakePlatform(var release: ReleaseInfo?) : UpdatePlatform {
        var fetches = 0
        var allowed = true
        var permissionOpened = 0
        val installed = mutableListOf<File>()
        var downloadFails = false
        var fetchFails = false
        var gate: CompletableDeferred<Unit>? = null
        override suspend fun fetchLatest(): ReleaseInfo? {
            fetches++
            gate?.await()
            if (fetchFails) throw IOException("offline")
            return release
        }
        override suspend fun download(release: ReleaseInfo, onProgress: (Float) -> Unit): File {
            if (downloadFails) throw IOException("cut")
            onProgress(0.5f); onProgress(1f)
            return File("antiscroll-${release.version}.apk")
        }
        override fun canInstall() = allowed
        override fun openInstallPermission() { permissionOpened++ }
        override fun install(apk: File) { installed += apk }
    }

    private fun TestScope.controller(p: FakePlatform, installed: String = "0.1.5") = UpdateController(p, installed, this)

    @Test fun `nothing is checked until the app is opened`() = runTest {
        val p = FakePlatform(latest)
        val c = controller(p)
        advanceUntilIdle()
        assertEquals(0, p.fetches)
        assertEquals(UpdateState.None, c.state.value)
    }

    @Test fun `opening the app shows a newer version`() = runTest {
        val p = FakePlatform(latest)
        val c = controller(p)
        c.checkOnOpen(); advanceUntilIdle()
        assertEquals(1, p.fetches)
        assertEquals(UpdateState.Available(latest), c.state.value)
    }

    @Test fun `same or older version shows nothing`() = runTest {
        val p = FakePlatform(latest)
        val c = controller(p, installed = "0.1.7")
        c.checkOnOpen(); advanceUntilIdle()
        assertEquals(UpdateState.None, c.state.value)
    }

    @Test fun `offline or api error stays silent`() = runTest {
        val p = FakePlatform(latest).apply { fetchFails = true }
        val c = controller(p)
        c.checkOnOpen(); advanceUntilIdle()
        assertEquals(UpdateState.None, c.state.value)
        val c2 = controller(FakePlatform(null))
        c2.checkOnOpen(); advanceUntilIdle()
        assertEquals(UpdateState.None, c2.state.value)
    }

    @Test fun `a check already running is not started twice`() = runTest {
        val p = FakePlatform(latest).apply { gate = CompletableDeferred() }
        val c = controller(p)
        c.checkOnOpen(); c.checkOnOpen(); advanceUntilIdle()
        p.gate!!.complete(Unit); advanceUntilIdle()
        assertEquals(1, p.fetches)
    }

    @Test fun `later hides the banner until the next opening`() = runTest {
        val p = FakePlatform(latest)
        val c = controller(p)
        c.checkOnOpen(); advanceUntilIdle()
        c.dismiss()
        assertEquals(UpdateState.None, c.state.value)
        c.checkOnOpen(); advanceUntilIdle()
        assertEquals(UpdateState.Available(latest), c.state.value)
    }

    @Test fun `update downloads then hands the apk to android`() = runTest {
        val p = FakePlatform(latest)
        val c = controller(p)
        c.checkOnOpen(); advanceUntilIdle()
        c.update(); advanceUntilIdle()
        assertEquals(listOf(apk), p.installed)
        assertEquals(UpdateState.Installing(latest, apk), c.state.value)
        c.onInstallResult(null)
        assertEquals(UpdateState.None, c.state.value)
    }

    @Test fun `without install permission it opens android settings then resumes`() = runTest {
        val p = FakePlatform(latest).apply { allowed = false }
        val c = controller(p)
        c.checkOnOpen(); advanceUntilIdle()
        c.update(); advanceUntilIdle()
        assertEquals(1, p.permissionOpened)
        assertEquals(UpdateState.NeedsPermission(latest, apk), c.state.value)
        c.onResume()
        assertTrue(p.installed.isEmpty())
        p.allowed = true
        c.onResume()
        assertEquals(listOf(apk), p.installed)
    }

    @Test fun `failed download can be retried`() = runTest {
        val p = FakePlatform(latest).apply { downloadFails = true }
        val c = controller(p)
        c.checkOnOpen(); advanceUntilIdle()
        c.update(); advanceUntilIdle()
        assertTrue(c.state.value is UpdateState.Failed)
        p.downloadFails = false
        c.update(); advanceUntilIdle()
        assertEquals(listOf(apk), p.installed)
    }

    @Test fun `cancelled install reports the error`() = runTest {
        val p = FakePlatform(latest)
        val c = controller(p)
        c.checkOnOpen(); advanceUntilIdle()
        c.update(); advanceUntilIdle()
        c.onInstallResult("Installation annulée.")
        assertEquals(UpdateState.Failed(latest, "Installation annulée."), c.state.value)
    }
}
