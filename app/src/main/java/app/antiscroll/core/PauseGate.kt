package app.antiscroll.core

/**
 * Pendant une pause (ou au plafond du jour), Instagram ne garde que ses messages et le profil.
 *
 * À l'ouverture, l'appli est envoyée sur ses messages ([Result.openInbox]). Ensuite, tout onglet
 * autre que messages ou profil (accueil, recherche, Reels) met fin à l'exception : le service
 * ferme Instagram et affiche l'écran de blocage.
 *
 * Prudence : les identifiants d'Instagram peuvent changer. Tant qu'un écran de messages (ou de
 * profil) n'a pas été reconnu, l'exception finit toute seule après quelques secondes : si la
 * reconnaissance casse, Instagram est bloqué en entier.
 */
class PauseGate(
    private val rules: DetectionRules = DetectionRules.DEFAULT,
    /** Nombre de liens à essayer pour ouvrir les messages. */
    private val links: Int = 1,
    /** Temps laissé à Instagram pour s'afficher avant de l'envoyer sur ses messages. */
    private val startMs: Long = 1_500,
    /** Temps laissé à un lien pour afficher les messages. */
    private val linkMs: Long = 3_000,
    /** Barre d'onglets visible sans savoir où l'on est : toléré le temps d'un changement d'écran. */
    private val unclearMs: Long = 1_500,
    /** Absence plus courte que ça : pas une réouverture (l'écran actif est parfois mal annoncé). */
    private val blinkMs: Long = 1_500,
) {
    /** [exempt] : ne pas bloquer cet écran. [openInbox] : numéro du lien vers les messages à ouvrir. */
    data class Result(val exempt: Boolean, val openInbox: Int? = null)

    enum class Place { MESSAGES, PROFILE, FORBIDDEN, UNCLEAR, UNKNOWN }

    private enum class State { AWAY, OPENING, INSIDE, CLOSED }

    private var state = State.AWAY
    private var enteredMs = 0L
    private var linkAtMs: Long? = null
    private var link = 0
    private var unclearSinceMs: Long? = null
    private var leftMs: Long? = null

    /** Instagram est à l'écran pendant une pause : l'écran est à relire régulièrement. */
    val isWatching: Boolean get() = state != State.AWAY && leftMs == null

    fun apply(snapshot: ScreenSnapshot, detection: Detection, nowMs: Long, paused: Boolean): Result {
        if (!paused) {
            state = State.AWAY
            leftMs = null
            return BLOCKED
        }
        // Volet des notifications : on n'a pas quitté l'appli.
        if (snapshot.packageName == null || snapshot.packageName == DetectionRules.SYSTEM_UI_PACKAGE) return BLOCKED
        if (detection.app?.messagesInPause != true) {
            if (state != State.AWAY && leftMs == null) leftMs = nowMs
            return BLOCKED
        }
        val left = leftMs
        leftMs = null
        if (state == State.AWAY || (left != null && (state == State.CLOSED || nowMs - left > blinkMs))) {
            state = State.OPENING
            enteredMs = nowMs
            linkAtMs = null
            link = 0
            unclearSinceMs = null
        }
        val place = place(snapshot, detection)
        return when (state) {
            State.OPENING -> opening(place, nowMs)
            State.INSIDE -> inside(place, nowMs)
            State.AWAY, State.CLOSED -> BLOCKED
        }
    }

    private fun opening(place: Place, nowMs: Long): Result {
        if (place == Place.MESSAGES) {
            state = State.INSIDE
            return ALLOWED
        }
        val last = linkAtMs
        if (last == null) {
            if (place == Place.UNKNOWN && nowMs - enteredMs < startMs) return ALLOWED
            return open(nowMs)
        }
        if (nowMs - last < linkMs) return ALLOWED
        if (link < links) return open(nowMs)
        state = if (place == Place.PROFILE) State.INSIDE else State.CLOSED
        return if (state == State.INSIDE) ALLOWED else BLOCKED
    }

    private fun open(nowMs: Long): Result {
        linkAtMs = nowMs
        return Result(exempt = true, openInbox = link++)
    }

    private fun inside(place: Place, nowMs: Long): Result {
        if (place != Place.UNCLEAR) unclearSinceMs = null
        val close = when (place) {
            Place.FORBIDDEN -> true
            Place.UNCLEAR -> nowMs - (unclearSinceMs ?: nowMs.also { unclearSinceMs = it }) >= unclearMs
            else -> false
        }
        if (close) state = State.CLOSED
        return if (close) BLOCKED else ALLOWED
    }

    /** Où l'on est dans Instagram. */
    fun place(snapshot: ScreenSnapshot, detection: Detection): Place {
        val ids = snapshot.viewIds
        return when {
            ids.any { it in rules.messageViewIds || it in rules.inboxViewIds } -> Place.MESSAGES
            // Un reel envoyé en message se regarde ; le suivant, non.
            detection is Detection.ShortFeed -> if (detection.shared) Place.UNKNOWN else Place.FORBIDDEN
            snapshot.selectedIds.any { it in rules.pauseClosedTabIds } -> Place.FORBIDDEN
            snapshot.selectedIds.any { it in rules.pauseOpenTabIds } || ids.any { it in rules.profileViewIds } -> Place.PROFILE
            // Après un démarrage à froid, Instagram n'annonce aucun onglet sélectionné.
            rules.tabBarViewIds[detection.app].orEmpty().any { it in ids } -> Place.UNCLEAR
            else -> Place.UNKNOWN
        }
    }

    private companion object {
        val ALLOWED = Result(exempt = true)
        val BLOCKED = Result(exempt = false)
    }
}
