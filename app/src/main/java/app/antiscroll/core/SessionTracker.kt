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

data class TrackerState(
    val sessionMs: Long = 0,
    val todayMs: Long = 0,
    val todayByApp: Map<MonitoredApp, Long> = emptyMap(),
    val swipesToday: Int = 0,
    val blocksToday: Int = 0,
    val blockedUntilMs: Long? = null,
    val inFeed: Boolean = false,
    /** Jour (epochDay) auquel se rapportent les compteurs « today ». */
    val day: Long? = null,
) {
    fun toDayStats(): DayStats? = day?.let { DayStats(it, todayByApp, blocksToday) }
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
            day = stats.epochDay,
        )
    }

    fun update(nowMs: Long, detection: Detection): Action {
        rollDay(nowMs)

        if (limits.hardcore) return hardcore(nowMs, detection)

        state.blockedUntilMs?.let { until ->
            if (nowMs < until) {
                leaveFeed(nowMs)
                return detection.app?.let { Action.Block(until, BlockReason.COOLDOWN, it) } ?: Action.None
            }
            state = state.copy(blockedUntilMs = null)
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

        val cap = limits.dailyCapMs
        val reason = when {
            cap != null && state.todayMs >= cap -> BlockReason.DAILY_CAP
            state.sessionMs >= limits.sessionMaxMs -> BlockReason.SESSION_LIMIT
            else -> null
        }
        if (reason != null) {
            val until = nowMs + limits.cooldownMs
            state = state.copy(blockedUntilMs = until, blocksToday = state.blocksToday + 1)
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
        if (state.blockedUntilMs != null) state = state.copy(blockedUntilMs = null)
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

    /** Mode hardcore : fil d'accueil fermé pour trop de scroll (compté comme une fermeture). */
    fun onFeedClosed(nowMs: Long) {
        rollDay(nowMs)
        state = state.copy(blocksToday = state.blocksToday + 1)
    }

    /** Une vidéo passée dans le flux (pour les stats). */
    fun onSwipe() {
        if (state.inFeed) state = state.copy(swipesToday = state.swipesToday + 1)
    }

    fun remainingBlockMs(nowMs: Long): Long = ((state.blockedUntilMs ?: nowMs) - nowMs).coerceAtLeast(0)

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

    private fun rollDay(nowMs: Long) {
        val d = dayOf(nowMs)
        if (day != null && d != day) {
            state = state.copy(todayMs = 0, todayByApp = emptyMap(), swipesToday = 0, blocksToday = 0)
        }
        day = d
        if (state.day != d) state = state.copy(day = d)
    }
}
