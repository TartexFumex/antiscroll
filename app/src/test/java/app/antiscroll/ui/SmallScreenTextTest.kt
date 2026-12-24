package app.antiscroll.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.antiscroll.core.BlockReason
import app.antiscroll.core.MonitoredApp
import app.antiscroll.core.puzzle.Anagram
import app.antiscroll.core.puzzle.Difficulty
import app.antiscroll.core.puzzle.NumberOrder
import app.antiscroll.core.puzzle.Puzzle
import app.antiscroll.core.puzzle.PuzzleFactory
import app.antiscroll.core.puzzle.PuzzleRules
import app.antiscroll.data.Settings
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Très petit écran (320 dp de large) et police à 150 % : aucun texte de bouton ou de puce ne doit
 * passer à la ligne ni être coupé (bugs vus sur Galaxy A56 : « 1 » au lieu de « 12 », « 2 mi », « Extrê-me »).
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w320dp-h640dp-xhdpi")
// Vrai moteur de rendu : sinon Robolectric ne mesure pas la largeur réelle des textes.
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SmallScreenTextTest {
    @get:Rule val rule = createComposeRule()

    @Before fun bigFont() = RuntimeEnvironment.setFontScale(1.5f)

    /** Chaque texte [label] tient sur une ligne, sans être coupé. */
    private fun assertOnOneLine(vararg labels: String) {
        labels.forEach { label ->
            val nodes = rule.onAllNodesWithText(label, useUnmergedTree = true).fetchSemanticsNodes()
            check(nodes.isNotEmpty()) { "« $label » introuvable" }
            nodes.forEach { node ->
                val results = mutableListOf<TextLayoutResult>()
                node.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(results)
                val layout = results.single()
                assertEquals("« $label » passe à la ligne", 1, layout.lineCount)
                val inked = layout.getLineRight(0) - layout.getLineLeft(0)
                assertTrue("« $label » est coupé : $inked px pour ${layout.size.width} px", inked <= layout.size.width + 1)
            }
        }
    }

    private fun play(d: Difficulty, puzzle: Puzzle) {
        rule.setContent { PuzzleGameScreen({}, {}, PuzzleRules(d) { listOf(puzzle) }, { 0L }, memoryShowMs = 1_000_000L) }
    }

    @Test fun `numbers 1 to 20 fit in their tiles`() {
        play(Difficulty.HARD, NumberOrder((1..20).toList().shuffled(Random(1))))
        assertOnOneLine(*(1..20).map { it.toString() }.toTypedArray())
    }

    @Test fun `numbers and letters fit in extreme`() {
        play(Difficulty.EXTREME, PuzzleFactory(Random(2), Difficulty.EXTREME).numberOrder())
        assertOnOneLine("1", "8", "A", "H")
    }

    @Test fun `keypad keys fit`() {
        play(Difficulty.EXTREME, PuzzleFactory(Random(3), Difficulty.EXTREME).arithmetic())
        assertOnOneLine("1", "0", "OK", "⌫")
    }

    @Test fun `typed sequence keypad fits`() {
        play(Difficulty.HARD, PuzzleFactory(Random(4), Difficulty.HARD).sequence())
        assertOnOneLine("9", "OK")
    }

    @Test fun `sequence choices fit`() {
        val p = PuzzleFactory(Random(5), Difficulty.EASY).sequence()
        play(Difficulty.EASY, p)
        assertOnOneLine(*p.options.map { it.toString() }.toTypedArray())
    }

    @Test fun `ten letter word and its buttons fit`() {
        play(Difficulty.EXTREME, Anagram("ORDINATEUR", "RUETANIDRO".toList()))
        assertOnOneLine("Effacer", "Valider", "T", "N")
    }

    @Test fun `block screen with mini game fits and scrolls`() = blockScreenFits(BlockReason.SESSION_LIMIT, "5:00")

    @Test fun `daily cap screen with mini game fits and scrolls`() = blockScreenFits(BlockReason.DAILY_CAP, "Demain")

    private fun blockScreenFits(reason: BlockReason, ring: String) {
        var played = false
        rule.mainClock.autoAdvance = false
        rule.setContent {
            BlockScreen(
                5 * 60_000L, reason, MonitoredApp.INSTAGRAM, 60 * 60_000L, {}, clock = { 0L },
                miniGameText = "Réussis le mini-jeu pour gagner un peu de temps.", onMiniGame = { played = true },
                notice = "Bravo, tu as gagné un peu de temps.",
            )
        }
        assertOnOneLine("Mini-jeu", "Retour à l'accueil", ring)
        // L'écran défile : après un glissement vers le haut, les deux boutons sont entiers à l'écran.
        // (Horloge figée à cause du compte à rebours : on fait avancer les images à la main.)
        rule.onRoot().performTouchInput { swipeUp() }
        rule.mainClock.advanceTimeBy(2_000)
        val screen = rule.onRoot().fetchSemanticsNode().boundsInRoot
        listOf("Mini-jeu", "Retour à l'accueil").forEach {
            val b = rule.onNodeWithText(it).fetchSemanticsNode().boundsInRoot
            assertTrue("« $it » coupé : $b dans $screen", b.top >= screen.top && b.bottom <= screen.bottom + 1)
        }
        rule.onNodeWithText("Mini-jeu").performClick()
        assertTrue(played)
    }

    @Test fun `mini game back button fits`() {
        rule.setContent {
            PuzzleGameScreen({}, {}, PuzzleRules(Difficulty.EXTREME) { listOf(NumberOrder((1..20).toList())) }, { 0L }, homeLabel = "Retour à la pause", header = "Mini-jeu")
        }
        assertOnOneLine("Retour à la pause", "Mini-jeu")
    }

    @Test fun `classic mini game level chips fit`() {
        rule.setContent { AntiscrollTheme(dark = false) { AntiscrollApp(TAB_LIMITS, {}) { LimitsScreen(Settings()) {} } } }
        rule.onNodeWithText("Extrême").performScrollTo()
        assertOnOneLine("Facile", "Difficile", "Extrême")
    }

    @Test fun `hardcore settings chips fit`() {
        rule.setContent {
            AntiscrollTheme(dark = true) {
                AntiscrollApp(TAB_LIMITS, {}) { LimitsScreen(Settings(hardcore = true, puzzleGame = true, puzzleDifficulty = Difficulty.EXTREME)) {} }
            }
        }
        Settings.FEED_SCROLL_CHOICES.forEach { rule.onAllNodesWithText(app.antiscroll.core.formatShortDuration(it), useUnmergedTree = true)[0].performScrollTo() }
        assertOnOneLine("15 s", "30 s", "1 min", "5 min")
        rule.onAllNodesWithText("Difficile", useUnmergedTree = true)[0].performScrollTo()
        assertOnOneLine("Facile", "Difficile")
        // « Extrême » est aussi la valeur affichée à droite de « Niveau du jeu » : les deux tiennent.
        assertOnOneLine("Extrême")
    }

    @Test fun `classic settings chips fit`() {
        rule.setContent { AntiscrollTheme(dark = false) { AntiscrollApp(TAB_LIMITS, {}) { LimitsScreen(Settings()) {} } } }
        assertOnOneLine("2", "15", "30")
    }

    @Test fun `four tab labels fit`() {
        rule.setContent { AntiscrollTheme(dark = false) { AntiscrollApp(TAB_GAMES, {}) {} } }
        assertOnOneLine("Accueil", "Apps", "Jeux", "Limites")
    }

    @Test fun `games tab fits`() {
        rule.setContent { AntiscrollTheme(dark = false) { AntiscrollApp(TAB_GAMES, {}) { GamesScreen(Difficulty.EXTREME, {}, {}) } } }
        assertOnOneLine("Facile", "Difficile", "Série au hasard")
        // « Extrême » : la puce et la valeur à droite de « Niveau ».
        assertOnOneLine("Extrême")
        // Les noms de jeux peuvent passer à la ligne (ligne de liste), mais chaque ligne reste entière.
        app.antiscroll.core.puzzle.PuzzleKind.entries.forEach {
            val row = rule.onNodeWithTag("play-${it.name}").performScrollTo().fetchSemanticsNode()
            assertEquals(row.size.height.toFloat(), row.boundsInRoot.height, 1f)
        }
    }

    @Test fun `free play win screen fits`() {
        rule.setContent {
            FreePlayScreen(Difficulty.EASY, null, {}, clock = { 0L }, rules = { PuzzleRules { listOf(Anagram("OUI", "IUO".toList())) } })
        }
        assertOnOneLine("Retour aux jeux")
        listOf(2, 1, 0).forEach { rule.onNodeWithTag("letter-$it").performScrollTo().performClick() }
        rule.onNodeWithTag("anagram-ok").performScrollTo().performClick()
        assertOnOneLine("Bravo !", "Rejouer", "Retour aux jeux")
    }

    /** Un élément [tag] est entier à l'écran (pas coupé en largeur ni en hauteur). */
    private fun assertWhole(tag: String) {
        val node = rule.onNodeWithTag(tag).performScrollTo().fetchSemanticsNode()
        assertEquals("$tag coupé en hauteur", node.size.height.toFloat(), node.boundsInRoot.height, 1f)
        assertEquals("$tag coupé en largeur", node.size.width.toFloat(), node.boundsInRoot.width, 1f)
    }

    @Test fun `extreme stroop names fit`() {
        val p = PuzzleFactory(Random(3), Difficulty.EXTREME).stroop()
        play(Difficulty.EXTREME, p)
        assertOnOneLine(*app.antiscroll.core.puzzle.Ink.entries.map { it.word }.toTypedArray())
        p.choices.forEach { assertWhole("ink-${it.name}") }
    }

    @Test fun `every capital fits without breaking a word`() {
        val all = app.antiscroll.core.puzzle.Countries.ALL
        val rounds = all.chunked(6).map { app.antiscroll.core.puzzle.CapitalRound(it.first(), it) }
        play(Difficulty.EXTREME, app.antiscroll.core.puzzle.CapitalQuiz(rounds))
        val broken = mutableListOf<String>()
        rounds.forEach { round ->
            round.options.forEach { assertWhole("capital-${it.code}") }
            broken += brokenWords()
            rule.onNodeWithTag("capital-${round.country.code}").performScrollTo().performClick()
        }
        assertTrue("Coupés au milieu d'un mot : $broken", broken.isEmpty())
    }

    @Test fun `chronology events fit, years shown`() {
        val all = app.antiscroll.core.puzzle.HistoricEvents.ALL
        val broken = mutableListOf<String>()
        // Par lots de 5 (Extrême) ; 4 placés : leur année s'affiche et réduit la place du texte.
        val batches = all.chunked(5).filter { it.size == 5 }
        var batch by androidx.compose.runtime.mutableStateOf(batches.first())
        rule.setContent {
            androidx.compose.runtime.key(batch) {
                PuzzleGameScreen({}, {}, PuzzleRules(Difficulty.EXTREME) { listOf(app.antiscroll.core.puzzle.Chronology(batch)) }, { 0L })
            }
        }
        batches.forEach { events ->
            batch = events
            rule.waitForIdle()
            events.forEach { assertWhole("event-${it.year}") }
            events.sortedBy { it.year }.take(4).forEach { rule.onNodeWithTag("event-${it.year}").performScrollTo().performClick() }
            events.forEach { assertWhole("event-${it.year}") }
            broken += brokenWords()
        }
        assertTrue("Coupés au milieu d'un mot : $broken", broken.isEmpty())
    }

    /** Aucun texte à l'écran n'est coupé au milieu d'un mot (sauf après un trait d'union). */
    private fun assertNoWordBroken() {
        val broken = brokenWords()
        assertTrue("Coupés au milieu d'un mot : $broken", broken.isEmpty())
    }

    private fun brokenWords(): List<String> {
        val broken = mutableListOf<String>()
        rule.onAllNodes(androidx.compose.ui.test.hasSetTextAction().not() and androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true)
            .fetchSemanticsNodes().forEach { node ->
                val results = mutableListOf<TextLayoutResult>()
                node.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(results)
                val layout = results.single()
                val text = layout.layoutInput.text.text
                (0 until layout.lineCount - 1).forEach { line ->
                    val end = layout.getLineEnd(line)
                    val before = text.getOrNull(end - 1)
                    if (before != null && before.isLetter() && text.getOrNull(end)?.isLetter() == true) broken += text
                }
            }
        return broken.distinct()
    }
}
