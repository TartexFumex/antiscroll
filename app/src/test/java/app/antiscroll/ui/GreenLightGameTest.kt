package app.antiscroll.ui

import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.antiscroll.core.puzzle.Difficulty
import app.antiscroll.core.puzzle.GreenLight
import app.antiscroll.core.puzzle.Light
import app.antiscroll.core.puzzle.LightSignal
import app.antiscroll.core.puzzle.PuzzleRules
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Feu vert joué au doigt, horloge des images avancée à la main. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h914dp-xxhdpi")
class GreenLightGameTest {
    @get:Rule val rule = createComposeRule()

    private var unlocked = 0
    private val delayMs = 1_000L
    private val windowMs = 600L

    @Before fun freeze() { rule.mainClock.autoAdvance = false }

    private fun start(vararg lights: Light) {
        val game = GreenLight(lights.map { LightSignal(it, delayMs) }, windowMs)
        rule.setContent {
            PuzzleGameScreen({ unlocked++ }, {}, PuzzleRules(Difficulty.HARD) { listOf(game) }, clock = { rule.mainClock.currentTime })
        }
        advance(LIGHT_LEAD_MS)
    }

    private fun advance(ms: Long) = rule.mainClock.advanceTimeBy(ms)
    private fun tap() { rule.onNodeWithTag("light").performClick(); advance(32) }
    private fun assertLight(name: String) = rule.onNodeWithTag("light").assertContentDescriptionEquals("Rond $name")
    private fun assertMiss(text: String) {
        rule.onNodeWithTag("puzzle-correction").assertTextEquals("Raté. $text")
        assertEquals(0, unlocked)
    }

    @Test fun `greens caught and trap left alone win, with reaction times`() {
        start(Light.GREEN, Light.RED, Light.GREEN)
        assertLight("gris")
        advance(delayMs + 50)
        assertLight("vert")
        advance(200)
        tap()
        assertLight("gris")
        rule.onNodeWithTag("light-progress").assertTextEquals("1 / 2")
        rule.onNodeWithTag("light-reaction", useUnmergedTree = true).assertExists()
        advance(delayMs + 50)
        assertLight("rouge")
        advance(windowMs)
        assertLight("gris")
        advance(delayMs)
        assertLight("vert")
        tap()
        rule.onNodeWithTag("light-progress").assertTextEquals("2 / 2")
        assertEquals(0, unlocked)
        advance(LIGHT_RESULT_MS + 50)
        assertEquals(1, unlocked)
    }

    @Test fun `tapping while grey is too early, then a new series starts`() {
        start(Light.GREEN)
        advance(LIGHT_IGNORE_MS + 100)
        tap()
        assertMiss("Trop tôt : attends le vert.")
        advance(MISS_SHOW_MS + 100)
        rule.onNodeWithTag("puzzle-restart").assertIsDisplayed()
        assertLight("gris")
    }

    @Test fun `missing the green is too late`() {
        start(Light.GREEN)
        advance(delayMs + windowMs + 100)
        assertMiss("Trop tard : il fallait toucher en moins de 0,60 s.")
        assertLight("vert")
    }

    @Test fun `tapping a trap fails`() {
        start(Light.ORANGE, Light.GREEN)
        advance(delayMs + 50)
        tap()
        assertMiss("Orange : il ne fallait pas toucher.")
        assertLight("orange")
    }

    @Test fun `an accidental double tap is not too early`() {
        start(Light.GREEN, Light.GREEN)
        advance(delayMs + 50)
        tap()
        tap()
        rule.onNodeWithTag("puzzle-correction").assertDoesNotExist()
        advance(delayMs + 50)
        tap()
        advance(LIGHT_RESULT_MS + 50)
        assertEquals(1, unlocked)
    }

    /** Pas le temps de défiler en jouant : le rond est entier d'emblée, même après une erreur. */
    @Test @Config(sdk = [34], qualifiers = "w320dp-h640dp-xhdpi")
    // Vrai moteur de rendu : sinon la hauteur des textes n'est pas mesurée.
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `the light is whole without scrolling on a small screen with big font`() {
        RuntimeEnvironment.setFontScale(1.5f)
        start(Light.RED, Light.ORANGE, Light.GREEN)
        advance(LIGHT_IGNORE_MS + 50)
        tap()
        assertWholeLight()
        advance(MISS_SHOW_MS + 100)
        rule.onNodeWithTag("puzzle-restart").assertIsDisplayed()
        assertWholeLight()
    }

    private fun assertWholeLight() {
        val node = rule.onNodeWithTag("light").fetchSemanticsNode()
        assertEquals(node.size.height.toFloat(), node.boundsInRoot.height, 1f)
        assertEquals(node.size.width.toFloat(), node.boundsInRoot.width, 1f)
    }
}
