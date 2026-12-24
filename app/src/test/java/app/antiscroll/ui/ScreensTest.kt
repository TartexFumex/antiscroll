package app.antiscroll.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.antiscroll.core.BlockReason
import app.antiscroll.core.DayStats
import app.antiscroll.core.Detection
import app.antiscroll.core.Limits.Companion.MINUTE
import app.antiscroll.core.MonitoredApp
import app.antiscroll.core.TrackerState
import app.antiscroll.core.puzzle.Difficulty
import app.antiscroll.core.puzzle.PuzzleKind
import app.antiscroll.data.Settings
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Vérifie que les écrans affichent ce que montrent les maquettes du brief. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h914dp-xxhdpi")
class ScreensTest {
    @get:Rule val rule = createComposeRule()

    private val today = TrackerState(
        todayMs = 38 * MINUTE,
        todayByApp = mapOf(MonitoredApp.YOUTUBE to 21 * MINUTE, MonitoredApp.INSTAGRAM to 17 * MINUTE),
        sessionMs = 8 * MINUTE,
        day = 100,
    )
    private val week = (94L..100L).map { DayStats(it, mapOf(MonitoredApp.YOUTUBE to it * MINUTE / 10), if (it % 3 == 0L) 1 else 0) }

    @Test fun `home shows today total, per feed time and weekly blocks`() {
        rule.setContent {
            AntiscrollTheme(dark = false) {
                AntiscrollApp(0, {}) { HomeScreen(today, week, Settings(dailyCapMinutes = 60), serviceEnabled = true) {} }
            }
        }
        rule.onNodeWithText("Aujourd'hui").assertIsDisplayed()
        rule.onNodeWithText("38 min").assertIsDisplayed()
        rule.onNodeWithText("Plafond du jour : 60 min").assertIsDisplayed()
        rule.onNodeWithText("Shorts").assertIsDisplayed()
        rule.onNodeWithText("21 min").assertIsDisplayed()
        rule.onNodeWithText("Reels").assertIsDisplayed()
        rule.onNodeWithText("17 min").assertIsDisplayed()
        rule.onNodeWithText("2 blocages").performScrollTo().assertIsDisplayed()
    }

    @Test fun `home without daily cap shows the current session`() {
        rule.setContent { AntiscrollTheme(dark = false) { AntiscrollApp(0, {}) { HomeScreen(today, week, Settings(), true) {} } } }
        rule.onNodeWithText("Session en cours : 8 min sur 20 min").assertIsDisplayed()
    }

    @Test fun `home asks to enable the service when it is off`() {
        var clicked = false
        rule.setContent { AntiscrollTheme(dark = false) { AntiscrollApp(0, {}) { HomeScreen(today, week, Settings(), false) { clicked = true } } } }
        rule.onNodeWithText("Ouvrir les réglages d'accessibilité").performClick()
        assertEquals(true, clicked)
    }

    @Test fun `apps screen toggles an app`() {
        val changes = mutableListOf<Pair<MonitoredApp, Boolean>>()
        rule.setContent {
            AntiscrollTheme(dark = false) {
                AntiscrollApp(1, {}) {
                    AppsScreen(Settings(), true, Detection.ShortFeed(MonitoredApp.INSTAGRAM), { a, on -> changes += a to on }, {})
                }
            }
        }
        rule.onNodeWithText("Reels uniquement").assertIsDisplayed()
        rule.onNodeWithText("Tout le fil").assertIsDisplayed()
        rule.onNodeWithText("Service actif").assertIsDisplayed()
        rule.onNodeWithText("En ce moment : Reels, le temps compte").performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag("toggle-YOUTUBE").assertIsOn()
        rule.onNodeWithTag("toggle-TIKTOK").assertIsOff().performClick()
        assertEquals(listOf(MonitoredApp.TIKTOK to true), changes)
    }

    @Test fun `limits screen changes cooldown with chips`() {
        var settings = Settings()
        rule.setContent { AntiscrollTheme(dark = false) { AntiscrollApp(TAB_LIMITS, {}) { LimitsScreen(settings) { settings = it(settings) } } } }
        rule.onNodeWithText("Session max").assertIsDisplayed()
        rule.onNodeWithText("20 min").assertIsDisplayed()
        rule.onNodeWithText("aucun").assertIsDisplayed()
        rule.onNodeWithText("15").performClick()
        assertEquals(15, settings.cooldownMinutes)
        rule.onNodeWithTag("warn-toggle").performScrollTo().performClick()
        assertEquals(false, settings.warnEnabled)
    }

    @Test fun `block titles follow the reason`() {
        assertEquals("Respire.", blockTitle(BlockReason.SESSION_LIMIT))
        assertEquals("Toujours en pause.", blockTitle(BlockReason.COOLDOWN))
        assertEquals("Plafond du jour atteint.", blockTitle(BlockReason.DAILY_CAP))
    }

    @Test fun `dark theme renders the home screen`() {
        rule.setContent { AntiscrollTheme(dark = true) { AntiscrollApp(0, {}) { HomeScreen(today, week, Settings(), true) {} } } }
        rule.onNodeWithText("38 min").assertIsDisplayed()
    }

    @Test fun `apps show their logos`() {
        rule.setContent {
            AntiscrollTheme(dark = false) {
                AntiscrollApp(1, {}) { AppsScreen(Settings(), true, Detection.Ignored, { _, _ -> }, {}) }
            }
        }
        MonitoredApp.entries.forEach { rule.onNodeWithContentDescription("Logo ${it.label}").assertExists() }
    }

    @Test fun `home rows show logos of watched apps`() {
        rule.setContent { AntiscrollTheme(dark = false) { AntiscrollApp(0, {}) { HomeScreen(today, week, Settings(), true) {} } } }
        rule.onNodeWithTag("logo-YOUTUBE").assertIsDisplayed()
        rule.onNodeWithTag("logo-INSTAGRAM").assertIsDisplayed()
    }

    @Test fun `bottom menu has an icon per tab`() {
        rule.setContent { AntiscrollTheme(dark = false) { AntiscrollApp(0, {}) {} } }
        TABS.indices.forEach { rule.onNodeWithTag("tab-icon-$it", useUnmergedTree = true).assertIsDisplayed() }
        rule.onNodeWithText("Accueil").assertIsDisplayed()
    }

    @Test fun `tabs switch screens`() {
        var tab = 0
        rule.setContent { AntiscrollTheme(dark = false) { AntiscrollApp(tab, { tab = it }) {} } }
        rule.onNodeWithText("Limites").performClick()
        assertEquals(TAB_LIMITS, tab)
        rule.onNodeWithText("Jeux").performClick()
        assertEquals(TAB_GAMES, tab)
    }

    @Test fun `block screen shows countdown and locked app`() {
        var home = false
        val now = 1_000_000L
        rule.mainClock.autoAdvance = false
        rule.setContent {
            AntiscrollTheme(dark = false) {
                BlockScreen(now + 5 * MINUTE, BlockReason.SESSION_LIMIT, MonitoredApp.INSTAGRAM, 20 * MINUTE, { home = true }, clock = { now })
            }
        }
        rule.onNodeWithText("Respire.").assertIsDisplayed()
        rule.onNodeWithText("20 min de Reels aujourd'hui.").assertIsDisplayed()
        rule.onNodeWithText("inspire… expire…").assertIsDisplayed()
        rule.onNodeWithText("5:00").assertIsDisplayed()
        rule.onNodeWithText("Instagram reste verrouillé jusqu'à la fin du compte à rebours, sauf tes messages et ton profil.").assertIsDisplayed()
        rule.onNodeWithText("Retour à l'accueil").performClick()
        assertEquals(true, home)
    }

    @Test fun `block screen offers the mini game in classic mode`() {
        var played = false
        val now = 1_000_000L
        rule.mainClock.autoAdvance = false
        rule.setContent {
            AntiscrollTheme(dark = false) {
                BlockScreen(
                    now + 4 * MINUTE, BlockReason.SESSION_LIMIT, MonitoredApp.YOUTUBE, 20 * MINUTE, {}, clock = { now },
                    totalMs = 5 * MINUTE, miniGameText = "Réussis le mini-jeu pour gagner un peu de temps.",
                    onMiniGame = { played = true }, notice = "Bravo, tu as gagné un peu de temps.",
                )
            }
        }
        rule.onNodeWithText("Réussis le mini-jeu pour gagner un peu de temps.").assertIsDisplayed()
        rule.onNodeWithText("Bravo, tu as gagné un peu de temps.").assertIsDisplayed()
        rule.onNodeWithText("Mini-jeu").performClick()
        assertEquals(true, played)
    }

    @Test fun `no mini game button without an offer or after the pause`() {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            AntiscrollTheme(dark = false) {
                BlockScreen(0, BlockReason.COOLDOWN, MonitoredApp.YOUTUBE, 0, {}, clock = { 10 }, miniGameText = "offre")
            }
        }
        rule.onAllNodesWithText("Mini-jeu").assertCountEquals(0)
    }

    @Test fun `classic limits show the mini game level`() {
        var settings = Settings()
        rule.setContent { AntiscrollTheme(dark = false) { AntiscrollApp(TAB_LIMITS, {}) { LimitsScreen(settings) { settings = it(settings) } } } }
        rule.onNodeWithText(MINI_GAME_TEXT).performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Difficile").performScrollTo().performClick()
        assertEquals(Difficulty.HARD, settings.puzzleDifficulty)
    }

    @Test fun `games sub menu lets you untick games but keeps at least one`() {
        var settings by mutableStateOf(Settings())
        rule.setContent { AntiscrollTheme(dark = false) { AntiscrollApp(TAB_LIMITS, {}) { LimitsScreen(settings) { settings = it(settings) } } } }
        rule.onNodeWithTag("games-row").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Tous").assertIsDisplayed()
        rule.onNodeWithTag("games-row").performClick()
        rule.onNodeWithText("Mini-jeux").assertIsDisplayed()
        PuzzleKind.entries.forEach { rule.onNodeWithText(it.title).performScrollTo().assertIsDisplayed() }
        PuzzleKind.entries.drop(1).forEach { rule.onNodeWithTag("game-${it.name}").performScrollTo().assertIsOn().performClick() }
        assertEquals(setOf(PuzzleKind.ARITHMETIC), settings.puzzleKinds)
        // Le dernier jeu coché ne se décoche pas.
        rule.onNodeWithTag("game-ARITHMETIC").performScrollTo().performClick()
        assertEquals(setOf(PuzzleKind.ARITHMETIC), settings.puzzleKinds)
        rule.onNodeWithTag("game-ARITHMETIC").assertIsOn()
        rule.onNodeWithTag("game-FLAGS").performScrollTo().performClick()
        rule.onNodeWithTag("games-back").performScrollTo().performClick()
        rule.onNodeWithText("2 sur 11").performScrollTo().assertIsDisplayed()
    }

    @Test fun `games row sits under the game mode in hardcore`() {
        rule.setContent {
            AntiscrollTheme(dark = false) {
                AntiscrollApp(TAB_LIMITS, {}) { LimitsScreen(Settings(hardcore = true, puzzleGame = true, puzzleKinds = setOf(PuzzleKind.MEMORY))) {} }
            }
        }
        rule.onNodeWithText("1 sur 11").performScrollTo().assertIsDisplayed()
    }

    @Test fun `block screen after countdown`() {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            AntiscrollTheme(dark = true) {
                BlockScreen(0, BlockReason.COOLDOWN, MonitoredApp.YOUTUBE, 0, {}, clock = { 10 })
            }
        }
        rule.onNodeWithText("Toujours en pause.").assertIsDisplayed()
        rule.onNodeWithText("0:00").assertIsDisplayed()
        rule.onAllNodesWithText("inspire… expire…").assertCountEquals(0)
        rule.onNodeWithText("Pause terminée. Tu peux reprendre, ou faire autre chose.").assertIsDisplayed()
    }

    @Test fun `hardcore toggle turns the mode on`() {
        var settings = Settings()
        rule.setContent { AntiscrollTheme(dark = false) { AntiscrollApp(TAB_LIMITS, {}) { LimitsScreen(settings) { settings = it(settings) } } } }
        rule.onNodeWithTag("session-slider").assertIsEnabled()
        rule.onNodeWithTag("hardcore-toggle").assertIsOff().performClick()
        assertEquals(true, settings.hardcore)
    }

    @Test fun `hardcore greys out the time limits`() {
        var settings = Settings(hardcore = true)
        rule.setContent { AntiscrollTheme(dark = false) { AntiscrollApp(TAB_LIMITS, {}) { LimitsScreen(settings) { settings = it(settings) } } } }
        rule.onNodeWithTag("hardcore-toggle").assertIsOn()
        rule.onNodeWithText(HARDCORE_ON_TEXT).assertIsDisplayed()
        rule.onNodeWithTag("session-slider").assertIsNotEnabled()
        rule.onNodeWithTag("daily-slider").performScrollTo().assertIsNotEnabled()
        rule.onNodeWithTag("warn-toggle").performScrollTo().assertIsNotEnabled()
        rule.onNodeWithText("15").performScrollTo().assertIsNotEnabled().performClick()
        assertEquals(Settings(hardcore = true), settings)
    }

    @Test fun `home shows hardcore closings instead of the session`() {
        rule.setContent {
            AntiscrollTheme(dark = false) {
                AntiscrollApp(0, {}) { HomeScreen(today.copy(blocksToday = 3), week, Settings(hardcore = true), true) {} }
            }
        }
        rule.onNodeWithText("3 fermetures").assertIsDisplayed()
        rule.onAllNodesWithText("Session en cours", substring = true).assertCountEquals(0)
    }

    @Test fun `hardcore lets you choose the feed scroll time`() {
        var settings = Settings(hardcore = true, cooldownMinutes = 15)
        rule.setContent { AntiscrollTheme(dark = false) { AntiscrollApp(TAB_LIMITS, {}) { LimitsScreen(settings) { settings = it(settings) } } } }
        rule.onNodeWithText("Scroll du fil d'accueil").assertIsDisplayed()
        rule.onNodeWithText("5 min").performClick()
        assertEquals(300, settings.feedScrollSeconds)
        rule.onNodeWithText("30 s").performClick()
        assertEquals(30, settings.feedScrollSeconds)
        rule.onNodeWithText("15 s").performClick()
        assertEquals(15, settings.feedScrollSeconds)
    }

    @Test fun `feed scroll time is hidden without hardcore`() {
        rule.setContent { AntiscrollTheme(dark = false) { AntiscrollApp(TAB_LIMITS, {}) { LimitsScreen(Settings()) {} } } }
        rule.onAllNodesWithText("Scroll du fil d'accueil").assertCountEquals(0)
    }

    @Test fun `game mode toggle appears with hardcore and turns on`() {
        var settings = Settings(hardcore = true)
        rule.setContent { AntiscrollTheme(dark = false) { AntiscrollApp(TAB_LIMITS, {}) { LimitsScreen(settings) { settings = it(settings) } } } }
        rule.onNodeWithText(PUZZLE_GAME_TEXT).performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag("puzzle-toggle").assertIsOff().performClick()
        assertEquals(true, settings.puzzleGame)
    }

    @Test fun `game mode toggle is hidden without hardcore`() {
        rule.setContent { AntiscrollTheme(dark = false) { AntiscrollApp(TAB_LIMITS, {}) { LimitsScreen(Settings()) {} } } }
        rule.onAllNodesWithText("Mode jeu").assertCountEquals(0)
    }

    @Test fun `game level chips appear once the game is on`() {
        var settings = Settings(hardcore = true, puzzleGame = true)
        rule.setContent { AntiscrollTheme(dark = false) { AntiscrollApp(TAB_LIMITS, {}) { LimitsScreen(settings) { settings = it(settings) } } } }
        rule.onNodeWithText("Niveau du jeu").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Extrême").performScrollTo().performClick()
        assertEquals(app.antiscroll.core.puzzle.Difficulty.EXTREME, settings.puzzleDifficulty)
    }

    @Test fun `game level chips are hidden while the game is off`() {
        rule.setContent { AntiscrollTheme(dark = false) { AntiscrollApp(TAB_LIMITS, {}) { LimitsScreen(Settings(hardcore = true)) {} } } }
        rule.onAllNodesWithText("Niveau du jeu").assertCountEquals(0)
    }

    @Test fun `apps and limits say that some changes wait for the end of the pause`() {
        var tab by mutableStateOf(TAB_LIMITS)
        var paused by mutableStateOf(true)
        rule.setContent {
            AntiscrollTheme(dark = false) {
                AntiscrollApp(tab, {}) {
                    if (tab == TAB_LIMITS) LimitsScreen(Settings(), paused) {}
                    else AppsScreen(Settings(), true, Detection.Ignored, { _, _ -> }, {}, paused)
                }
            }
        }
        rule.onNodeWithText(PAUSED_TEXT).assertIsDisplayed()
        tab = TAB_APPS
        rule.onNodeWithText(PAUSED_TEXT).assertIsDisplayed()
        paused = false
        rule.onAllNodesWithText(PAUSED_TEXT).assertCountEquals(0)
    }

    @Test fun `daily cap screen says tomorrow, without a countdown`() {
        rule.mainClock.autoAdvance = false
        rule.setContent { BlockScreen(9 * 60 * MINUTE, BlockReason.DAILY_CAP, MonitoredApp.YOUTUBE, 60 * MINUTE, {}, clock = { 0L }) }
        rule.onNodeWithText("Demain").assertIsDisplayed()
        rule.onNodeWithText("C'est fini pour aujourd'hui. Le reste de l'appli YouTube reste ouvert.").assertExists()
        rule.onAllNodesWithText("540:00").assertCountEquals(0)
        assertEquals("C'est fini pour aujourd'hui. Rendez-vous demain.", capText(MonitoredApp.TIKTOK))
    }

    @Test fun `hardcore home shows closures instead of zero minutes`() {
        val w = (94L..100L).map { DayStats(it, blocks = if (it == 100L) 8 else if (it == 99L) 4 else 0) }
        rule.setContent {
            AntiscrollTheme(dark = false) {
                AntiscrollApp(0, {}) { HomeScreen(TrackerState(blocksToday = 8, day = 100), w, Settings(hardcore = true), true) {} }
            }
        }
        rule.onNodeWithText("8 fermetures").assertIsDisplayed()
        rule.onNodeWithText("12 fermetures").assertExists()
        rule.onAllNodesWithText("0 min").assertCountEquals(0)
        fun height(day: Long) = rule.onNodeWithTag("week-bar-$day").fetchSemanticsNode().size.height
        assertEquals(height(100) / 2f, height(99).toFloat(), 2f)
        assertEquals("1 fermeture", closuresText(1))
    }

    @Test fun `a service killed by the phone is said to be stopped`() {
        var tab by mutableStateOf(TAB_HOME)
        var stopped by mutableStateOf(true)
        rule.setContent {
            AntiscrollTheme(dark = false) {
                AntiscrollApp(tab, {}) {
                    if (tab == TAB_HOME) HomeScreen(today, week, Settings(), true, stopped) {}
                    else AppsScreen(Settings(), true, Detection.Ignored, { _, _ -> }, {}, serviceStopped = stopped)
                }
            }
        }
        rule.onNodeWithText("Antiscroll est arrêté").assertIsDisplayed()
        tab = TAB_APPS
        rule.onNodeWithText("Antiscroll est arrêté").performScrollTo().assertIsDisplayed()
        rule.onAllNodesWithText("Service actif").assertCountEquals(0)
        stopped = false
        rule.onNodeWithText("Service actif").performScrollTo().assertIsDisplayed()
        rule.onAllNodesWithText("Antiscroll est arrêté").assertCountEquals(0)
    }
}
