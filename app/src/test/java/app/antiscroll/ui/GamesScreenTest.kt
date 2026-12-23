package app.antiscroll.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.antiscroll.core.puzzle.Arithmetic
import app.antiscroll.core.puzzle.Difficulty
import app.antiscroll.core.puzzle.PuzzleKind
import app.antiscroll.core.puzzle.PuzzleRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Onglet Jeux : parties libres, avec un niveau propre à l'onglet. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h914dp-xxhdpi")
class GamesScreenTest {
    @get:Rule val rule = createComposeRule()

    @Test fun `level chips change only the games tab level`() {
        var level = Difficulty.EASY
        rule.setContent { AntiscrollTheme(dark = false) { AntiscrollApp(TAB_GAMES, {}) { GamesScreen(level, { level = it }, {}) } } }
        rule.onNodeWithText("Extrême").performClick()
        assertEquals(Difficulty.EXTREME, level)
    }

    @Test fun `series button and each game start a free game`() {
        val played = mutableListOf<PuzzleKind?>()
        rule.setContent { AntiscrollTheme(dark = false) { AntiscrollApp(TAB_GAMES, {}) { GamesScreen(Difficulty.EASY, {}, { played += it }) } } }
        rule.onNodeWithTag("play-series").performClick()
        PuzzleKind.entries.forEach { rule.onNodeWithTag("play-${it.name}").performScrollTo().performClick() }
        assertEquals(listOf<PuzzleKind?>(null) + PuzzleKind.entries, played)
    }

    @Test fun `random series uses the level`() {
        val rules = freePlayRules(Difficulty.HARD, null)
        val series = rules.newSeries(0L)
        assertEquals(4, series.size)
        assertEquals(4, series.puzzles.map { it.kind }.toSet().size)
        assertEquals(Difficulty.HARD.timeLimitMs, series.timeLimitMs)
    }

    @Test fun `chosen game gives one puzzle of that game`() {
        PuzzleKind.entries.forEach { kind ->
            val series = freePlayRules(Difficulty.EXTREME, kind).newSeries(0L)
            assertEquals(listOf(kind), series.puzzles.map { it.kind })
            assertEquals(Difficulty.EXTREME.timeLimitMs, series.timeLimitMs)
        }
    }

    private fun startFreePlay(onExit: () -> Unit = {}) {
        rule.setContent {
            AntiscrollTheme(dark = false) {
                FreePlayScreen(Difficulty.EASY, PuzzleKind.ARITHMETIC, onExit, clock = { 0L },
                    rules = { PuzzleRules { listOf(Arithmetic(2, Arithmetic.Op.PLUS, 3)) } })
            }
        }
    }

    private fun answer(vararg keys: String) {
        keys.forEach { rule.onNodeWithTag("key-$it").performScrollTo().performClick() }
        rule.onNodeWithTag("key-ok").performScrollTo().performClick()
    }

    @Test fun `winning shows bravo then replay starts a new game`() {
        startFreePlay()
        rule.onNodeWithText("Jeux · Facile").assertIsDisplayed()
        answer("5")
        rule.onNodeWithTag("free-win").assertIsDisplayed()
        rule.onNodeWithTag("free-again").performClick()
        rule.onNodeWithTag("puzzle-title").assertIsDisplayed()
        answer("5")
        rule.onNodeWithTag("free-win").assertIsDisplayed()
    }

    @Test fun `wrong answer restarts without leaving`() {
        var exited = false
        startFreePlay { exited = true }
        answer("4")
        rule.mainClock.advanceTimeBy(MISS_SHOW_MS + 100)
        rule.onNodeWithTag("puzzle-restart").assertIsDisplayed()
        assertTrue(!exited)
    }

    @Test fun `back buttons leave the free game`() {
        var exits = 0
        startFreePlay { exits++ }
        rule.onNodeWithText("Retour aux jeux").performClick()
        assertEquals(1, exits)
        answer("5")
        rule.onNodeWithTag("free-exit").performClick()
        assertEquals(2, exits)
    }

}
