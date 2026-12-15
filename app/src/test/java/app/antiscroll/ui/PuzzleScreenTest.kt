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
        rule.onNodeWithText("Raté : nouvelle série.").assertIsDisplayed()
        rule.onNodeWithTag("puzzle-step").assertTextEquals("Défi 1 / 3")
        rule.onNodeWithTag("puzzle-title").assertTextEquals("Nombres dans l'ordre")
        assertEquals(0, unlocked)
    }

    @Test fun `wrong taps fail memory, order and calculation`() {
        start(listOf(memory, order, arithmetic), listOf(order, arithmetic, memory), listOf(arithmetic, memory, order), listOf(sequence, memory, order))
        rule.mainClock.advanceTimeBy(MEMORY_SHOW_MS + 100)
        tap("cell-btn-0") // éteinte
        rule.onNodeWithTag("puzzle-title").assertTextEquals("Nombres dans l'ordre")
        tap("num-2") // 1 attendu
        rule.onNodeWithTag("puzzle-title").assertTextEquals("Calcul mental")
        tap("key-8"); tap("key-4"); tap("key-ok")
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
}
