package app.antiscroll.core

import kotlin.math.abs

/**
 * Mode hardcore : mesure le scroll dans le fil d'accueil des applis surveillées (fil Instagram,
 * accueil YouTube). Au-delà de [budgetMs] de scroll actif, le fil est fermé ; il le reste à
 * chaque nouveau scroll tant qu'on n'a pas arrêté de scroller pendant [restMs].
 *
 * Seul le temps passé à faire défiler compte : regarder une story, lire un message ou
 * regarder une vidéo sans toucher l'écran ne consomme rien.
 */
class FeedScrollMeter(
    var budgetMs: Long = 2 * Limits.MINUTE,
    /** Deux défilements plus proches que ça = on scrolle sans s'arrêter. */
    private val gapMs: Long = 3 * Limits.SECOND,
    /** Un défilement isolé compte pour cette durée. */
    private val singleScrollMs: Long = Limits.SECOND,
    private val restMs: Long = 10 * Limits.MINUTE,
) {
    var activeMs = 0L
        private set
    private var lastScrollMs: Long? = null
    private var exhausted = false

    /** Un défilement compté. Renvoie vrai s'il faut fermer le fil. */
    fun onScroll(nowMs: Long): Boolean {
        val last = lastScrollMs
        if (last != null && nowMs - last > restMs) {
            activeMs = 0
            exhausted = false
        }
        activeMs += if (last == null || nowMs - last > gapMs) singleScrollMs else nowMs - last
        lastScrollMs = nowMs
        if (activeMs >= budgetMs) exhausted = true
        return exhausted
    }

    companion object {
        /**
         * Ce défilement est-il du scroll de fil ?
         * Les défilements horizontaux (barre des stories, carrousels) ne comptent pas. Quand l'appli
         * ne donne pas la distance (0, 0), on ne compte que les listes hautes, pas la barre des stories.
         */
        fun isFeedScroll(deltaX: Int, deltaY: Int, sourceHeight: Int, screenHeight: Int): Boolean = when {
            deltaY != 0 -> abs(deltaY) >= abs(deltaX)
            deltaX != 0 -> false
            else -> screenHeight > 0 && sourceHeight >= screenHeight / 2
        }
    }
}
