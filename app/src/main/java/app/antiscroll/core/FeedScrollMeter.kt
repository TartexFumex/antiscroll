package app.antiscroll.core

import kotlin.math.abs

/**
 * Mode hardcore : mesure le scroll dans le fil d'accueil des applis surveillées (fil Instagram,
 * accueil YouTube). Au-delà de [budgetMs] de scroll actif, le fil est fermé ; il le reste à
 * chaque nouveau scroll tant qu'on n'a pas arrêté de scroller pendant [restMs].
 *
 * Seul le temps passé à faire défiler compte : regarder une story, lire un message ou
 * regarder une vidéo sans toucher l'écran ne consomme rien.
 *
 * Seuls les vrais défilements comptent : les événements qu'envoie l'appli en s'ouvrant
 * (chargement, retour en haut du fil) sont ignorés pendant [openingMs], et quand l'appli donne
 * la position dans la liste, il faut que le fil ait bougé d'au moins un post. Une fois le budget
 * épuisé, on peut donc toujours rouvrir l'appli (stories, messages…) : seul un vrai défilement
 * du fil la referme.
 */
class FeedScrollMeter(
    var budgetMs: Long = 2 * Limits.MINUTE,
    /** Deux défilements plus proches que ça = on scrolle sans s'arrêter. */
    private val gapMs: Long = 3 * Limits.SECOND,
    /** Un défilement isolé compte pour cette durée. */
    private val singleScrollMs: Long = Limits.SECOND,
    private val restMs: Long = 10 * Limits.MINUTE,
    /** Après l'ouverture de l'appli, ses défilements automatiques ne referment pas le fil. */
    private val openingMs: Long = 2 * Limits.SECOND,
) {
    var activeMs = 0L
        private set
    private var lastScrollMs: Long? = null
    private var exhausted = false
    private var openedAtMs: Long? = null
    private var lastPosition = -1

    /** Budget épuisé : le prochain vrai défilement du fil le fermera. */
    val isExhausted: Boolean get() = exhausted

    /** L'appli vient d'être (r)ouverte : sa position dans le fil n'est plus connue. */
    fun onAppOpened(nowMs: Long) {
        openedAtMs = nowMs
        lastPosition = -1
    }

    /**
     * Un défilement du fil. Renvoie vrai s'il faut fermer le fil.
     *
     * @param position premier élément visible de la liste, -1 si inconnu
     * @param deltaY distance verticale, 0 si inconnue
     */
    fun onScroll(nowMs: Long, position: Int = -1, deltaY: Int = 0): Boolean {
        val last = lastScrollMs
        if (last != null && nowMs - last > restMs) {
            activeMs = 0
            exhausted = false
        }
        // L'appli qui s'ouvre (chargement, retour en haut du fil) n'est pas un défilement.
        val opened = openedAtMs
        if (opened != null && nowMs - opened < openingMs) {
            if (position >= 0) lastPosition = position
            return false
        }
        val previous = lastPosition
        if (position >= 0) lastPosition = position
        // Position connue mais inchangée : l'appli bouge toute seule (vidéo, mise en page),
        // le fil n'a pas défilé d'un post.
        if (deltaY == 0 && position >= 0 && (previous < 0 || position == previous)) return false
        if (exhausted) {
            lastScrollMs = nowMs
            return true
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
