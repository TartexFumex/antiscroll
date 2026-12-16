package app.antiscroll.data

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.antiscroll.core.puzzle.Difficulty
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class SettingsRepositoryTest {
    @Test fun `games tab level is saved apart from the modes level`() = runBlocking {
        val repo = SettingsRepository(ApplicationProvider.getApplicationContext())
        repo.update { it.copy(puzzleDifficulty = Difficulty.HARD) }
        repo.update { it.copy(freePlayDifficulty = Difficulty.EXTREME) }
        val s = repo.settings.first()
        assertEquals(Difficulty.EXTREME, s.freePlayDifficulty)
        assertEquals(Difficulty.HARD, s.puzzleDifficulty)
    }
}
