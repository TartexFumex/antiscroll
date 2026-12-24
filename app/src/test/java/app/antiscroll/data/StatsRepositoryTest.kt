package app.antiscroll.data

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.antiscroll.core.DayStats
import app.antiscroll.service.ServiceHarness
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class StatsRepositoryTest {
    /**
     * Le service enregistre depuis le fil principal. S'il s'arrête en pleine écriture, les
     * suivantes ne doivent pas l'attendre (ici le fil principal ne tourne plus du tout).
     */
    @Test fun `a save interrupted on the main thread does not block the next ones`() = runBlocking {
        val repo = StatsRepository(ApplicationProvider.getApplicationContext())
        val day = ServiceHarness.nextStart() / ServiceHarness.DAY // les anciens jours sont effacés : rester dans l'ordre des tests
        val service = CoroutineScope(Dispatchers.Main.immediate)
        service.launch { repo.save(DayStats(day)) }
        Thread.sleep(200)
        service.cancel()
        withTimeout(5_000) { launch(Dispatchers.IO) { repo.save(DayStats(day + 1, blocks = 2)) }.join() }
        assertEquals(DayStats(day + 1, blocks = 2), repo.day(day + 1))
    }
}
