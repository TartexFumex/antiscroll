package app.antiscroll.ui

import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.antiscroll.core.puzzle.Anagram
import app.antiscroll.core.puzzle.Arithmetic
import app.antiscroll.core.puzzle.Countries
import app.antiscroll.core.puzzle.FlagMatch
import app.antiscroll.core.puzzle.MapRound
import app.antiscroll.core.puzzle.WorldMapQuiz
import app.antiscroll.core.puzzle.MemoryGrid
import app.antiscroll.core.puzzle.NumberOrder
import app.antiscroll.core.puzzle.NumberSequence
import app.antiscroll.core.puzzle.Puzzle
import app.antiscroll.core.puzzle.PuzzleRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Petit écran et grande police (bug vu sur Galaxy A56) : aucun bouton du jeu ne doit être coupé
 * ni caché par « Retour à l'accueil ».
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w360dp-h640dp-xhdpi")
class PuzzleScreenSmallTest {
    @get:Rule val rule = createComposeRule()

    @Before fun bigFont() = RuntimeEnvironment.setFontScale(1.3f)

    private val all: List<Puzzle> = listOf(
        Arithmetic(98, Arithmetic.Op.MINUS, 23),
        NumberSequence(listOf(3, 6, 12, 24), 48, listOf(36, 48, 42, 30)),
        MemoryGrid(setOf(1, 5, 6, 8)),
        NumberOrder((1..12).toList()),
        Anagram("MONTAGNE", "GATNEMNO".toList()),
    )

    private var unlocked = 0

    private fun start(puzzles: List<Puzzle>) {
        rule.setContent { PuzzleGameScreen(onUnlocked = { unlocked++ }, onHome = {}, rules = PuzzleRules { puzzles }, clock = { 0L }) }
    }

    /** Le bouton est entier à l'écran et au-dessus de « Retour à l'accueil ». */
    private fun assertWhole(tag: String) {
        val node = rule.onNodeWithTag(tag).performScrollTo().fetchSemanticsNode()
        val home = rule.onNodeWithText("Retour à l'accueil").fetchSemanticsNode().boundsInRoot
        val b = node.boundsInRoot
        assertEquals("$tag coupé", node.size.height.toFloat(), b.height, 1f)
        assertTrue("$tag caché par Retour à l'accueil", b.bottom <= home.top)
    }

    private fun SemanticsNodeInteraction.tap() = performScrollTo().performClick()

    @Test fun `calculation keypad fits`() {
        start(listOf(all[0], all[1], all[2]))
        listOf("key-1", "key-9", "key-del", "key-0", "key-ok").forEach(::assertWhole)
        rule.onNodeWithTag("key-7").tap(); rule.onNodeWithTag("key-5").tap(); rule.onNodeWithTag("key-ok").tap()
        rule.onNodeWithTag("puzzle-title").assertExists()
    }

    @Test fun `sequence, memory, order and anagram fit`() {
        start(listOf(all[1], all[2], all[3]))
        listOf("option-36", "option-30").forEach(::assertWhole)
        rule.onNodeWithTag("option-48").tap()
        rule.mainClock.advanceTimeBy(MEMORY_SHOW_MS + 100)
        listOf("cell-btn-0", "cell-btn-8").forEach(::assertWhole)
        listOf(1, 5, 6, 8).forEach { rule.onNodeWithTag("cell-btn-$it").tap() }
        (1..12).forEach { assertWhole("num-$it") }
        (1..12).forEach { rule.onNodeWithTag("num-$it").tap() }
        rule.waitForIdle()
        assertEquals(1, unlocked)
    }

    @Test fun `anagram buttons fit`() {
        start(listOf(all[4], all[0], all[1]))
        listOf("letter-0", "letter-7", "anagram-del", "anagram-ok").forEach(::assertWhole)
    }

    @Test fun `extreme and hard layouts fit`() {
        val mem = MemoryGrid(setOf(0, 24), columns = 5, cells = 25)
        val order = NumberOrder((1..20).toList())
        val word = Anagram("ORDINATEUR", "RUETANIDRO".toList())
        start(listOf(mem, order, word))
        rule.mainClock.advanceTimeBy(MEMORY_SHOW_MS + 100)
        listOf("cell-btn-0", "cell-btn-24").forEach(::assertWhole)
        rule.onNodeWithTag("cell-btn-0").tap(); rule.onNodeWithTag("cell-btn-24").tap()
        listOf("num-1", "num-20").forEach(::assertWhole)
        (1..20).forEach { rule.onNodeWithTag("num-$it").tap() }
        listOf("letter-0", "letter-9", "anagram-ok").forEach(::assertWhole)
    }

    private fun c(code: String) = Countries.byCode(code)!!

    /** Noms les plus longs, cinq paires (Extrême), grande police : tout tient et se joue. */
    @Test fun `flags and world map fit with long names`() {
        val names = listOf("PG", "CF", "TT", "BA", "AE").map(::c)
        val flags = FlagMatch(names, names.reversed())
        val quiz = WorldMapQuiz(
            listOf(
                MapRound(c("LU"), listOf("PG", "CF", "TT", "BA", "AE", "LU").map(::c)),
                MapRound(c("BR"), listOf("BR", "AR", "PE", "CO").map(::c)),
            ),
        )
        start(listOf(flags, quiz, all[0]))
        names.forEach { assertWhole("country-${it.code}"); assertWhole("flag-${it.code}") }
        names.forEach { rule.onNodeWithTag("country-${it.code}").tap(); rule.onNodeWithTag("flag-${it.code}").tap() }
        rule.onNodeWithTag("world-map").assertExists()
        listOf("PG", "CF", "TT", "BA", "AE", "LU").forEach { assertWhole("answer-$it") }
        rule.onNodeWithTag("answer-LU").tap()
        rule.onNodeWithTag("answer-BR").tap()
        rule.onNodeWithTag("arith-question").assertExists()
    }
}
