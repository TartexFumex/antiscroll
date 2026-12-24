package app.antiscroll.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.antiscroll.core.Limits
import app.antiscroll.core.MonitoredApp
import app.antiscroll.core.puzzle.Difficulty
import app.antiscroll.core.puzzle.PuzzleKind
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class Settings(
    val enabledApps: Set<MonitoredApp> = setOf(MonitoredApp.YOUTUBE, MonitoredApp.INSTAGRAM),
    val sessionMinutes: Int = 20,
    val cooldownMinutes: Int = 5,
    /** 0 = pas de plafond quotidien. */
    val dailyCapMinutes: Int = 0,
    val warnEnabled: Boolean = true,
    /** Ferme Shorts, Reels et TikTok dès l'ouverture ; les curseurs de temps sont alors inactifs. */
    val hardcore: Boolean = false,
    /** Mode hardcore : secondes autorisées dans le fil d'accueil. */
    val feedScrollSeconds: Int = 120,
    /** Mode hardcore, option « jeu » : après une fermeture, casse-têtes à résoudre pour rouvrir les applis. */
    val puzzleGame: Boolean = false,
    /** Niveau du mode jeu. */
    val puzzleDifficulty: Difficulty = Difficulty.EASY,
    /** Mini-jeux présents dans les séries (hardcore et classique) ; jamais vide. */
    val puzzleKinds: Set<PuzzleKind> = PuzzleKind.ALL,
    /** Niveau de l'onglet Jeux (parties libres) ; ne change pas celui des modes. */
    val freePlayDifficulty: Difficulty = Difficulty.EASY,
) {
    fun toLimits() = Limits(
        sessionMaxMs = sessionMinutes * Limits.MINUTE,
        cooldownMs = cooldownMinutes * Limits.MINUTE,
        dailyCapMs = dailyCapMinutes.takeIf { it > 0 }?.let { it * Limits.MINUTE },
        warnEnabled = warnEnabled,
        hardcore = hardcore,
        feedScrollBudgetMs = feedScrollSeconds * Limits.SECOND,
    )

    /**
     * Réglages appliqués pendant une pause commencée avec les réglages [atStart] : ce qui la
     * lèverait (décocher une appli, passer en hardcore, changer le plafond du jour) attend sa fin.
     * Le reste, et cocher une appli de plus, s'applique tout de suite.
     */
    fun heldDuringPause(atStart: Settings): Settings = copy(
        enabledApps = enabledApps + atStart.enabledApps,
        hardcore = atStart.hardcore,
        dailyCapMinutes = atStart.dailyCapMinutes,
    )

    companion object {
        val COOLDOWN_CHOICES = listOf(2, 5, 15, 30)
        val FEED_SCROLL_CHOICES = listOf(15, 30, 60, 120, 300)
    }
}

private val Context.dataStore by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) {
    private object K {
        val apps = stringSetPreferencesKey("apps")
        val session = intPreferencesKey("session_min")
        val cooldown = intPreferencesKey("cooldown_min")
        val daily = intPreferencesKey("daily_cap_min")
        val warn = booleanPreferencesKey("warn")
        val hardcore = booleanPreferencesKey("hardcore")
        /** Ancien réglage en minutes (v0.1.4), repris s'il n'y a pas encore de réglage en secondes. */
        val feedScrollOldMinutes = intPreferencesKey("feed_scroll_min")
        val feedScroll = intPreferencesKey("feed_scroll_s")
        val puzzleGame = booleanPreferencesKey("puzzle_game")
        val puzzleDifficulty = stringPreferencesKey("puzzle_difficulty")
        /** Jeux décochés (plutôt que cochés) : un jeu ajouté dans une future version est actif d'office. */
        val puzzleKindsOff = stringSetPreferencesKey("puzzle_kinds_off")
        val freePlayDifficulty = stringPreferencesKey("free_play_difficulty")
    }

    val settings: Flow<Settings> = context.dataStore.data.map { it.toSettings() }

    suspend fun update(transform: (Settings) -> Settings) {
        context.dataStore.edit { prefs ->
            val s = transform(prefs.toSettings())
            prefs[K.apps] = s.enabledApps.map { it.name }.toSet()
            prefs[K.session] = s.sessionMinutes
            prefs[K.cooldown] = s.cooldownMinutes
            prefs[K.daily] = s.dailyCapMinutes
            prefs[K.warn] = s.warnEnabled
            prefs[K.hardcore] = s.hardcore
            prefs[K.feedScroll] = s.feedScrollSeconds
            prefs[K.puzzleGame] = s.puzzleGame
            prefs[K.puzzleDifficulty] = s.puzzleDifficulty.name
            prefs[K.puzzleKindsOff] = (PuzzleKind.ALL - s.puzzleKinds.ifEmpty { PuzzleKind.ALL }).map { it.name }.toSet()
            prefs[K.freePlayDifficulty] = s.freePlayDifficulty.name
        }
    }

    private fun Preferences.toSettings(): Settings {
        val d = Settings()
        return Settings(
            enabledApps = this[K.apps]?.mapNotNull { n -> MonitoredApp.entries.firstOrNull { it.name == n } }?.toSet()
                ?: d.enabledApps,
            sessionMinutes = this[K.session] ?: d.sessionMinutes,
            cooldownMinutes = this[K.cooldown] ?: d.cooldownMinutes,
            dailyCapMinutes = this[K.daily] ?: d.dailyCapMinutes,
            warnEnabled = this[K.warn] ?: d.warnEnabled,
            hardcore = this[K.hardcore] ?: d.hardcore,
            feedScrollSeconds = this[K.feedScroll] ?: this[K.feedScrollOldMinutes]?.let { it * 60 } ?: d.feedScrollSeconds,
            puzzleGame = this[K.puzzleGame] ?: d.puzzleGame,
            puzzleDifficulty = Difficulty.fromName(this[K.puzzleDifficulty]),
            puzzleKinds = (PuzzleKind.ALL.filterNot { it.name in this[K.puzzleKindsOff].orEmpty() }.toSet())
                .ifEmpty { PuzzleKind.ALL },
            freePlayDifficulty = Difficulty.fromName(this[K.freePlayDifficulty]),
        )
    }
}
