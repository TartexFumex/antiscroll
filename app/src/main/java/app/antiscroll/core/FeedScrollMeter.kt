package app.antiscroll.core

import kotlin.math.abs

/**
 * Mode hardcore : mesure le scroll dans le fil d'accueil des applis surveillées (fil Instagram,
 * accueil YouTube). Au-delà de [budgetMs] passées sur le fil, il est fermé ; il le reste à
 * chaque nouveau scroll tant qu'on n'a pas arrêté de scroller pendant [restMs].
 *
 * Le temps entre deux défilements compte tant qu'il reste sous [gapMs] : lire les posts en
 * faisant défiler le fil consomme le budget. Une pause plus longue (story, message, vidéo
 * regardée) ne compte pas.
 *
 * Seuls les vrais défilements comptent : les événements qu'envoie l'appli en s'ouvrant
 * (chargement, retour en haut du fil) sont ignorés pendant [openingMs], et quand l'appli donne
 * la position dans la liste, il faut que le fil ait bougé d'au moins un post. Une fois le budget
 * épuisé, on peut donc toujours rouvrir l'appli (stories, messages…) : seul un vrai défilement
 * du fil la referme.
 */
class FeedScrollMeter(
    var budgetMs: Long = 2 * Limits.MINUTE,
    /** Deux défilements plus proches que ça = on parcourt le fil sans s'arrêter. */
    private val gapMs: Long = 20 * Limits.SECOND,
    /** Un défilement isolé compte pour cette durée. */
    private val singleScrollMs: Long = Limits.SECOND,
    private val restMs: Long = 10 * Limits.MINUTE,
    /** Après l'ouverture de l'appli, ses défilements automatiques ne referment pas le fil. */
    private val openingMs: Long = 2 * Limits.SECOND,
    /** Déplacement du premier post visible au-delà duquel le fil a vraiment bougé. */
    private val minMovePx: Int = 24,
) {
    var activeMs = 0L
        private set
    private var lastScrollMs: Long? = null
    private var exhausted = false
    private var openedAtMs: Long? = null
    private var lastPosition = -1
    private var lastEnd = -1
    private var lastOffset: Int? = null

    /** Budget épuisé : le prochain vrai défilement du fil le fermera. */
    val isExhausted: Boolean get() = exhausted

    /** L'appli vient d'être (r)ouverte : sa position dans le fil n'est plus connue. */
    fun onAppOpened(nowMs: Long) {
        openedAtMs = nowMs
        lastPosition = -1
        lastEnd = -1
        lastOffset = null
    }

    /**
     * Un défilement du fil. Renvoie vrai s'il faut fermer le fil.
     *
     * @param position premier élément visible de la liste, -1 si inconnu
     * @param deltaY distance verticale, 0 si inconnue
     * @param end dernier élément visible de la liste, -1 si inconnu
     * @param offset haut du premier post visible à l'écran (px), null si inconnu
     */
    fun onScroll(nowMs: Long, position: Int = -1, deltaY: Int = 0, end: Int = -1, offset: Int? = null): Boolean {
        val last = lastScrollMs
        if (last != null && nowMs - last > restMs) {
            activeMs = 0
            exhausted = false
        }
        // L'appli qui s'ouvre (chargement, retour en haut du fil) n'est pas un défilement.
        val opened = openedAtMs
        if (opened != null && nowMs - opened < openingMs) {
            if (position >= 0) lastPosition = position
            if (end >= 0) lastEnd = end
            if (offset != null) lastOffset = offset
            return false
        }
        val previous = lastPosition
        val previousEnd = lastEnd
        if (position >= 0) lastPosition = position
        if (end >= 0) lastEnd = end
        val previousOffset = lastOffset
        if (offset != null) lastOffset = offset
        // Position connue mais inchangée : l'appli bouge toute seule (vidéo, mise en page),
        // le fil n'a pas défilé d'un post.
        val endMoved = end >= 0 && previousEnd >= 0 && end != previousEnd
        val slid = offset != null && previousOffset != null && abs(offset - previousOffset) >= minMovePx
        if (deltaY == 0 && position >= 0 && (previous < 0 || position == previous) && !endMoved && !slid) return false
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
