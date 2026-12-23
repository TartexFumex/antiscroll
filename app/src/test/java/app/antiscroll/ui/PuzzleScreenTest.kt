package app.antiscroll.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.antiscroll.core.puzzle.Anagram
import app.antiscroll.core.puzzle.Arithmetic
import app.antiscroll.core.puzzle.CapitalQuiz
import app.antiscroll.core.puzzle.CapitalRound
import app.antiscroll.core.puzzle.Chronology
import app.antiscroll.core.puzzle.HistoricEvent
import app.antiscroll.core.puzzle.Ink
import app.antiscroll.core.puzzle.StroopButtons
import app.antiscroll.core.puzzle.StroopQuiz
import app.antiscroll.core.puzzle.StroopRound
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
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Le mode jeu se joue au doigt : chaque casse-tête se résout, une erreur ou le temps relance une série. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h914dp-xxhdpi")
class PuzzleScreenTest {
    @get:Rule val rule = createComposeRule()

    private var now = 0L
    private var unlocked = 0
    private var home = 0
    private val series = mutableListOf<List<Puzzle>>()

    private val arithmetic = Arithmetic(47, Arithmetic.Op.PLUS, 38)
    private val sequence = NumberSequence(listOf(3, 6, 12, 24), 48, listOf(36, 48, 42, 30))
    private val memory = MemoryGrid(setOf(1, 5, 6, 8))
    private val order = NumberOrder(listOf(3, 1, 4, 2))
    private val anagram = Anagram("CALME", "MELAC".toList())

    private fun start(vararg draws: List<Puzzle>) {
        series += draws
        var i = 0
        val rules = PuzzleRules { series[(i++).coerceAtMost(series.lastIndex)] }
        rule.setContent {
            PuzzleGameScreen(onUnlocked = { unlocked++ }, onHome = { home++ }, rules = rules, clock = { now })
        }
    }

    private fun tap(tag: String) = rule.onNodeWithTag(tag).performClick()

    private fun solveArithmetic() { tap("key-8"); tap("key-5"); tap("key-ok") }
    private fun solveMemory() {
        rule.mainClock.advanceTimeBy(MEMORY_SHOW_MS + 100)
        memory.lit.forEach { tap("cell-btn-$it") }
    }
    private fun solveOrder() = (1..4).forEach { tap("num-$it") }
    /** M E L A C → C A L M E */
    private fun solveAnagram() { listOf(4, 3, 2, 0, 1).forEach { tap("letter-$it") }; tap("anagram-ok") }

    @Test fun `solving the three puzzles unlocks`() {
        start(listOf(arithmetic, sequence, memory))
        rule.onNodeWithTag("puzzle-title").assertTextEquals("Calcul mental")
        rule.onNodeWithTag("puzzle-step").assertTextEquals("Défi 1 / 3")
        rule.onNodeWithTag("arith-question").assertTextEquals("47 + 38")
        solveArithmetic()
        rule.onNodeWithTag("puzzle-title").assertTextEquals("Suite logique")
        rule.onNodeWithTag("puzzle-step").assertTextEquals("Défi 2 / 3")
        tap("option-48")
        rule.onNodeWithTag("puzzle-title").assertTextEquals("Mémoire de cases")
        solveMemory()
        rule.waitForIdle()
        assertEquals(1, unlocked)
    }

    @Test fun `number order and anagram can be solved`() {
        start(listOf(order, anagram, arithmetic))
        rule.onNodeWithTag("order-progress").assertTextEquals("0 / 4")
        solveOrder()
        rule.onNodeWithTag("puzzle-title").assertTextEquals("Mot mélangé")
        rule.onNodeWithTag("anagram-ok").assertIsNotEnabled()
        solveAnagram()
        rule.onNodeWithTag("puzzle-title").assertTextEquals("Calcul mental")
        solveArithmetic()
        rule.waitForIdle()
        assertEquals(1, unlocked)
    }

    @Test fun `anagram letters can be erased before validating`() {
        start(listOf(anagram, order, sequence))
        tap("letter-0"); tap("anagram-del")
        solveAnagram()
        rule.onNodeWithTag("puzzle-title").assertTextEquals("Nombres dans l'ordre")
    }

    @Test fun `a wrong answer starts a new series`() {
        start(listOf(arithmetic, sequence, memory), listOf(order, anagram, sequence))
        solveArithmetic()
        tap("option-36")
        rule.mainClock.advanceTimeBy(MISS_SHOW_MS + 100)
        rule.onNodeWithText("Raté : nouvelle série.").assertIsDisplayed()
        rule.onNodeWithTag("puzzle-step").assertTextEquals("Défi 1 / 3")
        rule.onNodeWithTag("puzzle-title").assertTextEquals("Nombres dans l'ordre")
        assertEquals(0, unlocked)
    }

    @Test fun `wrong taps fail memory, order and calculation`() {
        start(listOf(memory, order, arithmetic), listOf(order, arithmetic, memory), listOf(arithmetic, memory, order), listOf(sequence, memory, order))
        rule.mainClock.advanceTimeBy(MEMORY_SHOW_MS + 100)
        tap("cell-btn-0") // éteinte
        rule.onNodeWithTag("puzzle-correction").assertTextEquals("Raté. Les bonnes cases sont rallumées.")
        rule.mainClock.advanceTimeBy(MISS_SHOW_MS + 100)
        rule.onNodeWithTag("puzzle-title").assertTextEquals("Nombres dans l'ordre")
        tap("num-2") // 1 attendu
        rule.onNodeWithTag("puzzle-correction").assertTextEquals("Raté. Il fallait toucher 1.")
        rule.mainClock.advanceTimeBy(MISS_SHOW_MS + 100)
        rule.onNodeWithTag("puzzle-title").assertTextEquals("Calcul mental")
        tap("key-8"); tap("key-4"); tap("key-ok")
        rule.onNodeWithTag("puzzle-correction").assertTextEquals("Raté. 47 + 38 = 85")
        // Pendant l'affichage de la correction, le jeu ne répond plus.
        tap("key-8")
        rule.onNodeWithTag("arith-input").assertTextEquals("84")
        rule.mainClock.advanceTimeBy(MISS_SHOW_MS + 100)
        rule.onNodeWithTag("puzzle-title").assertTextEquals("Suite logique")
        assertEquals(0, unlocked)
    }

    @Test fun `memory cells cannot be tapped while they are shown`() {
        start(listOf(memory, order, arithmetic))
        rule.mainClock.autoAdvance = false
        rule.onNodeWithTag("cell-btn-1").assertIsNotEnabled()
        rule.mainClock.advanceTimeBy(MEMORY_SHOW_MS + 100)
        rule.onNodeWithText("Touche les 4 cases qui étaient allumées.").assertIsDisplayed()
    }

    @Test fun `the minute running out starts a new series`() {
        start(listOf(arithmetic, sequence, memory), listOf(order, anagram, sequence))
        rule.onNodeWithTag("puzzle-timer").assertTextEquals("1:00")
        now = 45_000
        rule.mainClock.advanceTimeBy(300)
        rule.onNodeWithTag("puzzle-timer").assertTextEquals("0:15")
        now = 60_000
        rule.mainClock.advanceTimeBy(300)
        rule.onNodeWithText("Temps écoulé : nouvelle série.").assertIsDisplayed()
        rule.onNodeWithTag("puzzle-title").assertTextEquals("Nombres dans l'ordre")
        rule.onNodeWithTag("puzzle-timer").assertTextEquals("1:00")
    }

    @Test fun `home button leaves the game`() {
        start(listOf(arithmetic, sequence, memory))
        rule.onNodeWithText("Retour à l'accueil").performClick()
        assertEquals(1, home)
        assertEquals(0, unlocked)
    }

    /* ---------- Niveaux ---------- */

    private fun startLevel(d: app.antiscroll.core.puzzle.Difficulty, puzzles: List<Puzzle>) {
        rule.setContent {
            PuzzleGameScreen(onUnlocked = { unlocked++ }, onHome = {}, rules = PuzzleRules(d) { puzzles }, clock = { now })
        }
    }

    @Test fun `extreme level plays five typed or harder puzzles in 45 seconds`() {
        val d = app.antiscroll.core.puzzle.Difficulty.EXTREME
        val f = app.antiscroll.core.puzzle.PuzzleFactory(kotlin.random.Random(3), d)
        val calc = Arithmetic(10, Arithmetic.Op.PLUS, 3, Arithmetic.Op.TIMES, 7)
        val seq = NumberSequence(listOf(3, 7, 15, 31), 63, emptyList())
        val mem = f.memory()
        val ord = NumberOrder(listOf("1", "A", "2", "B"), listOf("B", "2", "A", "1"))
        val ana = Anagram("PARAPLUIE", "EIULPARAP".toList())
        startLevel(d, listOf(calc, seq, mem, ord, ana))
        rule.onNodeWithTag("puzzle-step").assertTextEquals("Défi 1 / 5")
        rule.onNodeWithTag("puzzle-timer").assertTextEquals("0:45")
        rule.onNodeWithTag("arith-question").assertTextEquals("10 + 3 × 7")
        tap("key-3"); tap("key-1"); tap("key-ok")
        // Suite à taper au pavé.
        rule.onNodeWithTag("puzzle-title").assertTextEquals("Suite logique")
        tap("key-6"); tap("key-3"); tap("key-ok")
        // Mémoire 5×5, 8 cases, affichée 1,2 s.
        rule.onNodeWithTag("puzzle-title").assertTextEquals("Mémoire de cases")
        rule.mainClock.advanceTimeBy(d.memoryShowMs + 100)
        rule.onNodeWithTag("cell-btn-24").assertExists()
        mem.lit.forEach { tap("cell-btn-$it") }
        // 1, A, 2, B.
        rule.onNodeWithTag("puzzle-title").assertTextEquals("Nombres dans l'ordre")
        listOf("1", "A", "2", "B").forEach { tap("num-$it") }
        // P A R A P L U I E à partir de E I U L P A R A P.
        rule.onNodeWithTag("puzzle-title").assertTextEquals("Mot mélangé")
        listOf(4, 5, 6, 7, 8, 3, 2, 1, 0).forEach { tap("letter-$it") }
        tap("anagram-ok")
        rule.waitForIdle()
        assertEquals(1, unlocked)
    }

    @Test fun `a wrong typed sequence answer restarts`() {
        val d = app.antiscroll.core.puzzle.Difficulty.HARD
        startLevel(d, listOf(NumberSequence(listOf(2, 4, 6, 8), 10, emptyList()), arithmetic, memory, order))
        rule.onNodeWithTag("puzzle-step").assertTextEquals("Défi 1 / 4")
        tap("key-1"); tap("key-2"); tap("key-ok")
        rule.mainClock.advanceTimeBy(MISS_SHOW_MS + 100)
        rule.onNodeWithText("Raté : nouvelle série.").assertIsDisplayed()
    }

    @Test fun `letters out of order fail the extreme order puzzle`() {
        startLevel(app.antiscroll.core.puzzle.Difficulty.EXTREME, listOf(NumberOrder(listOf("1", "A", "2"), listOf("2", "A", "1")), arithmetic, memory, sequence, anagram))
        tap("num-1"); tap("num-2")
        rule.mainClock.advanceTimeBy(MISS_SHOW_MS + 100)
        rule.onNodeWithText("Raté : nouvelle série.").assertIsDisplayed()
    }

    private fun c(code: String) = Countries.byCode(code)!!
    private val flags = FlagMatch(listOf(c("FR"), c("JP"), c("BR")), listOf(c("BR"), c("FR"), c("JP")))
    private val quiz = WorldMapQuiz(
        listOf(
            MapRound(c("IT"), listOf(c("ES"), c("IT"), c("DE"), c("FR"))),
            MapRound(c("CA"), listOf(c("CA"), c("US"), c("MX"), c("BR"))),
        ),
    )

    @Test fun `flags match in either order then map streak unlocks`() {
        start(listOf(flags, quiz, arithmetic))
        rule.onNodeWithTag("puzzle-title").assertTextEquals("Pays et drapeaux")
        tap("country-FR"); tap("flag-FR")
        tap("flag-JP"); tap("country-JP")
        rule.onNodeWithTag("flags-progress").assertTextEquals("2 / 3")
        tap("country-BR"); tap("flag-BR")
        rule.onNodeWithTag("puzzle-title").assertTextEquals("Planisphère")
        rule.onNodeWithTag("map-progress").assertTextEquals("0 / 2")
        tap("answer-IT")
        rule.onNodeWithTag("map-progress").assertTextEquals("1 / 2")
        tap("answer-CA")
        solveArithmetic()
        assertEquals(1, unlocked)
    }

    @Test fun `wrong flag restarts the series`() {
        start(listOf(flags, quiz, arithmetic), listOf(arithmetic, memory, order))
        tap("country-FR"); tap("flag-JP")
        rule.mainClock.advanceTimeBy(MISS_SHOW_MS + 100)
        rule.onNodeWithTag("puzzle-restart").assertIsDisplayed()
        rule.onNodeWithTag("puzzle-title").assertTextEquals("Calcul mental")
    }

    @Test fun `a miss on the map breaks the streak`() {
        start(listOf(quiz, flags, arithmetic), listOf(arithmetic, memory, order))
        tap("answer-IT")
        tap("answer-US")
        rule.mainClock.advanceTimeBy(MISS_SHOW_MS + 100)
        rule.onNodeWithTag("puzzle-restart").assertIsDisplayed()
        rule.onNodeWithTag("puzzle-title").assertTextEquals("Calcul mental")
    }

    private val capitals = CapitalQuiz(
        listOf(
            CapitalRound(c("JP"), listOf(c("CN"), c("JP"), c("KR"), c("TH"))),
            CapitalRound(c("PE"), listOf(c("PE"), c("CL"), c("BO"), c("EC"))),
        ),
    )
    private val bastille = HistoricEvent("Prise de la Bastille", 1789)
    private val moon = HistoricEvent("Premiers pas sur la Lune", 1969)
    private val rome = HistoricEvent("Fondation légendaire de Rome", -753)
    private val chrono = Chronology(listOf(moon, rome, bastille))
    private val stroop = StroopQuiz(
        listOf(StroopRound(Ink.RED, Ink.BLUE), StroopRound(Ink.GREEN, Ink.RED)),
        listOf(Ink.RED, Ink.BLUE, Ink.GREEN, Ink.YELLOW),
        StroopButtons.SWATCHES,
    )

    @Test fun `capitals, chronology and stroop unlock`() {
        start(listOf(capitals, chrono, stroop))
        rule.onNodeWithTag("puzzle-title").assertTextEquals("Capitales")
        rule.onNodeWithText("Japon").assertIsDisplayed()
        rule.onNodeWithText("Tokyo").assertIsDisplayed()
        tap("capital-JP")
        rule.onNodeWithTag("capital-progress").assertTextEquals("1 / 2")
        rule.onNodeWithText("Lima").performClick()
        rule.onNodeWithTag("puzzle-title").assertTextEquals("Chronologie")
        tap("event--753")
        rule.onNodeWithTag("year--753", useUnmergedTree = true).assertTextEquals("1. −753")
        tap("event-1789"); tap("event-1969")
        rule.onNodeWithTag("puzzle-title").assertTextEquals("Stroop des couleurs")
        rule.onNodeWithTag("stroop-word").assertTextEquals("ROUGE")
        tap("ink-BLUE"); tap("ink-RED")
        assertEquals(1, unlocked)
    }

    @Test fun `wrong capital restarts the series`() {
        start(listOf(capitals, arithmetic, memory), listOf(arithmetic, memory, order))
        tap("capital-CN")
        rule.onNodeWithTag("puzzle-correction").assertTextEquals("Raté. Japon : Tokyo.")
        rule.mainClock.advanceTimeBy(MISS_SHOW_MS + 100)
        rule.onNodeWithTag("puzzle-restart").assertIsDisplayed()
    }

    @Test fun `events out of order show their year, then restart the series`() {
        start(listOf(chrono, arithmetic, memory), listOf(arithmetic, memory, order))
        rule.mainClock.autoAdvance = false
        tap("event-1789")
        rule.mainClock.advanceTimeByFrame()
        rule.onNodeWithTag("year-1789", useUnmergedTree = true).assertTextEquals("1789")
        rule.onNodeWithTag("puzzle-restart").assertDoesNotExist()
        // Autre appui pendant l'affichage : ignoré.
        tap("event--753")
        rule.onNodeWithTag("year--753", useUnmergedTree = true).assertDoesNotExist()
        rule.mainClock.advanceTimeBy(MISS_SHOW_MS + 100)
        rule.onNodeWithTag("puzzle-restart").assertIsDisplayed()
    }

    @Test fun `touching the word instead of the ink fails`() {
        start(listOf(stroop, arithmetic, memory), listOf(arithmetic, memory, order))
        tap("ink-RED")
        rule.mainClock.advanceTimeBy(MISS_SHOW_MS + 100)
        rule.onNodeWithTag("puzzle-restart").assertIsDisplayed()
    }
}
