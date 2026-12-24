package app.antiscroll.core

import java.time.Instant
import java.time.ZoneId

sealed interface Action {
    data object None : Action
    /** Alerte à 80 % : il reste [remainingMs] avant la pause. */
    data class Warn(val remainingMs: Long, val app: MonitoredApp) : Action
    /** Afficher l'écran de blocage jusqu'à [untilMs]. */
    data class Block(val untilMs: Long, val reason: BlockReason, val app: MonitoredApp) : Action
    /**
     * Mode hardcore : quitter le flux tout de suite (retour à l'écran d'accueil du téléphone).
     * [entered] est vrai à l'ouverture du flux, faux tant que le flux reste à l'écran.
     */
    data class Eject(val app: MonitoredApp, val entered: Boolean) : Action
}

enum class BlockReason { SESSION_LIMIT, DAILY_CAP, COOLDOWN }

/** Mode classique : ce que rapporte une série de mini-jeux réussie pendant un blocage. */
sealed interface MiniGameReward {
    /** Limite de scroll : la pause finit maintenant à [untilMs] ([savedMs] de moins). */
    data class PauseShortened(val untilMs: Long, val savedMs: Long) : MiniGameReward
    /** Plafond du jour : [addedMs] de plus pour aujourd'hui, le blocage est levé. */
    data class DayExtended(val addedMs: Long) : MiniGameReward
}

data class TrackerState(
    val sessionMs: Long = 0,
    val todayMs: Long = 0,
    val todayByApp: Map<MonitoredApp, Long> = emptyMap(),
    val blocksToday: Int = 0,
    val blockedUntilMs: Long? = null,
    val inFeed: Boolean = false,
    /** Ce qui a déclenché le blocage en cours ([BlockReason.SESSION_LIMIT] ou [BlockReason.DAILY_CAP]). */
    val blockCause: BlockReason? = null,
    /** Temps gagné aujourd'hui aux mini-jeux, ajouté au plafond quotidien. */
    val dailyBonusMs: Long = 0,
    /** Jour (epochDay) auquel se rapportent les compteurs « today ». */
    val day: Long? = null,
) {
    fun toSavedPause(): SavedPause? {
        return SavedPause(blockedUntilMs ?: return null, blockCause ?: return null)
    }

    fun toDayStats(): DayStats? = day?.let { DayStats(it, todayByApp, blocksToday, dailyBonusMs) }
}

/**
 * Compte le temps passé dans les flux de vidéos courtes et décide quand bloquer.
 * Pur Kotlin, horloge fournie par l'appelant : entièrement testable.
 *
 * La session est commune aux applis surveillées (passer d'Instagram à YouTube ne la remet pas
 * à zéro) et le blocage s'applique à toutes les applis surveillées.
 */
class SessionTracker(
    var limits: Limits = Limits(),
    private val dayOf: (Long) -> Long = { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay() },
) {
    /** Écart maximal compté entre deux mises à jour, au cas où des événements manquent. */
    private val maxStepMs = 10 * Limits.SECOND

    var state = TrackerState()
        private set

    private var lastTickMs: Long? = null
    private var lastFeedSeenMs: Long? = null
    private var warned = false
    private var day: Long? = null

    /** Reprend les compteurs du jour après un redémarrage du service. */
    fun restore(stats: DayStats, nowMs: Long) {
        if (stats.epochDay != dayOf(nowMs)) return
        day = stats.epochDay
        state = state.copy(
            todayMs = stats.totalMs,
            todayByApp = stats.byApp,
            blocksToday = stats.blocks,
            dailyBonusMs = stats.bonusMs,
            day = stats.epochDay,
        )
    }

    /** Reprend la pause en cours après un redémarrage du service. */
    fun restorePause(pause: SavedPause, nowMs: Long) {
        if (state.blockedUntilMs != null || pause.untilMs <= nowMs) return
        // Horloge du téléphone reculée depuis : une pause ne dure jamais plus d'un jour.
        if (pause.untilMs - nowMs > MAX_PAUSE_MS) return
        state = state.copy(blockedUntilMs = pause.untilMs, blockCause = pause.cause)
    }

    /** Une pause (mode classique) est-elle en cours ? */
    fun isPaused(nowMs: Long): Boolean = state.blockedUntilMs?.let { nowMs < it } == true

    /** [exempt] : écran qui reste ouvert pendant une pause (messages et profil Instagram, [PauseGate]). */
    fun update(nowMs: Long, detection: Detection, exempt: Boolean = false): Action {
        rollDay(nowMs)

        if (limits.hardcore) return hardcore(nowMs, detection)

        state.blockedUntilMs?.let { until ->
            if (nowMs < until) {
                leaveFeed(nowMs)
                val app = detection.app ?: return Action.None
                if (exempt) return Action.None
                // Plafond du jour : seul le flux est fermé, le reste de l'appli reste utilisable
                // (sauf Instagram, qui n'a que ses messages et le profil).
                if (state.blockCause == BlockReason.DAILY_CAP) {
                    return if (detection is Detection.ShortFeed || app.messagesInPause) Action.Block(until, BlockReason.DAILY_CAP, app) else Action.None
                }
                return Action.Block(until, BlockReason.COOLDOWN, app)
            }
            state = state.copy(blockedUntilMs = null, blockCause = null)
        }

        if (detection !is Detection.ShortFeed) {
            leaveFeed(nowMs)
            return Action.None
        }

        if (!state.inFeed) {
            val last = lastFeedSeenMs
            if (last == null || nowMs - last > limits.graceMs) resetSession()
            state = state.copy(inFeed = true)
        } else {
            val step = (nowMs - (lastTickMs ?: nowMs)).coerceIn(0, maxStepMs)
            val app = detection.app
            state = state.copy(
                sessionMs = state.sessionMs + step,
                todayMs = state.todayMs + step,
                todayByApp = state.todayByApp + (app to (state.todayByApp[app] ?: 0L) + step),
            )
        }
        lastTickMs = nowMs
        lastFeedSeenMs = nowMs

        val cap = limits.dailyCapMs?.let { it + state.dailyBonusMs }
        val reason = when {
            cap != null && state.todayMs >= cap -> BlockReason.DAILY_CAP
            state.sessionMs >= limits.sessionMaxMs -> BlockReason.SESSION_LIMIT
            else -> null
        }
        if (reason != null) {
            val until = if (reason == BlockReason.DAILY_CAP) nextDay(nowMs) else nowMs + limits.cooldownMs
            state = state.copy(blockedUntilMs = until, blockCause = reason, blocksToday = state.blocksToday + 1)
            resetSession()
            leaveFeed(nowMs)
            return Action.Block(until, reason, detection.app)
        }

        if (limits.warnEnabled && !warned && state.sessionMs >= limits.sessionMaxMs * limits.warnRatio) {
            warned = true
            return Action.Warn(limits.sessionMaxMs - state.sessionMs, detection.app)
        }
        return Action.None
    }

    /** Pas de compte à rebours ni de temps compté : chaque ouverture du flux est refermée. */
    private fun hardcore(nowMs: Long, detection: Detection): Action {
        if (state.blockedUntilMs != null) state = state.copy(blockedUntilMs = null, blockCause = null)
        // Une vidéo envoyée en message se regarde ; c'est le swipe suivant qui ferme.
        if (detection !is Detection.ShortFeed || detection.shared) {
            leaveFeed(nowMs)
            return Action.None
        }
        val entered = !state.inFeed
        if (entered) {
            resetSession()
            state = state.copy(inFeed = true, blocksToday = state.blocksToday + 1)
        }
        lastTickMs = null
        lastFeedSeenMs = nowMs
        return Action.Eject(detection.app, entered)
    }

    /**
     * Mode classique : la récompense qu'offrirait une série de mini-jeux réussie maintenant,
     * ou null s'il n'y a pas de blocage en cours. Sert à afficher le bouton « Mini-jeu ».
     */
    fun miniGameCause(nowMs: Long): BlockReason? {
        val until = state.blockedUntilMs ?: return null
        if (limits.hardcore || nowMs >= until) return null
        return state.blockCause
    }

    /**
     * Mode classique : série de mini-jeux réussie pendant un blocage.
     * - Limite de scroll : la pause restante est réduite de [PAUSE_CUT_RATIO] (10 %).
     * - Plafond du jour : [DAY_BONUS_RATIO] (5 %) du plafond est rendu pour aujourd'hui et le
     *   blocage est levé.
     * On peut rejouer tant que le blocage dure. Renvoie null s'il n'y a rien à gagner.
     */
    fun onMiniGameWon(nowMs: Long): MiniGameReward? {
        rollDay(nowMs)
        val cause = miniGameCause(nowMs) ?: return null
        val until = state.blockedUntilMs ?: return null
        return when (cause) {
            BlockReason.DAILY_CAP -> {
                val added = ((limits.dailyCapMs ?: 0L) * DAY_BONUS_RATIO).toLong()
                state = state.copy(dailyBonusMs = state.dailyBonusMs + added, blockedUntilMs = null, blockCause = null)
                MiniGameReward.DayExtended(added)
            }
            else -> {
                val saved = ((until - nowMs) * PAUSE_CUT_RATIO).toLong()
                state = state.copy(blockedUntilMs = until - saved)
                MiniGameReward.PauseShortened(until - saved, saved)
            }
        }
    }

    /** Mode hardcore : fil d'accueil fermé pour trop de scroll (compté comme une fermeture). */
    fun onFeedClosed(nowMs: Long) {
        rollDay(nowMs)
        state = state.copy(blocksToday = state.blocksToday + 1)
    }

    private fun leaveFeed(nowMs: Long) {
        if (state.inFeed) {
            lastFeedSeenMs = nowMs
            state = state.copy(inFeed = false)
        }
        lastTickMs = null
    }

    private fun resetSession() {
        state = state.copy(sessionMs = 0)
        warned = false
    }

    /** Premier instant du lendemain (minuit), par dichotomie sur [dayOf] : juste aussi au changement d'heure. */
    private fun nextDay(nowMs: Long): Long {
        val today = dayOf(nowMs)
        var before = nowMs
        var after = nowMs + MAX_PAUSE_MS
        while (after - before > 1) {
            val mid = (before + after) / 2
            if (dayOf(mid) == today) before = mid else after = mid
        }
        return after
    }

    private fun rollDay(nowMs: Long) {
        val d = dayOf(nowMs)
        if (day != null && d != day) {
            state = state.copy(todayMs = 0, todayByApp = emptyMap(), blocksToday = 0, dailyBonusMs = 0)
        }
        day = d
        if (state.day != d) state = state.copy(day = d)
    }

    companion object {
        /** Part de la pause restante enlevée par une série de mini-jeux réussie. */
        const val PAUSE_CUT_RATIO = 0.10
        /** Part du plafond quotidien rendue par une série de mini-jeux réussie. */
        const val DAY_BONUS_RATIO = 0.05
        /** Un jour, plus l'heure du passage à l'heure d'hiver. */
        private const val MAX_PAUSE_MS = 25 * 60 * Limits.MINUTE
    }
}
