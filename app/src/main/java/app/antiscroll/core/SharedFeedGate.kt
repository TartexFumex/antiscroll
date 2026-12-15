package app.antiscroll.core

/**
 * Laisse regarder une vidéo envoyée en message.
 *
 * Un flux ouvert juste après une conversation (messages Instagram, WhatsApp, Messenger…) est
 * marqué « envoyé ». Il le reste jusqu'au premier défilement dans le flux, ou au plus
 * [maxSharedMs] : à partir de là, c'est de nouveau du scroll et les règles normales s'appliquent.
 */
class SharedFeedGate(
    private val rules: DetectionRules = DetectionRules.DEFAULT,
    private val maxSharedMs: Long = 3 * Limits.MINUTE,
    /** Défilements ignorés juste après l'ouverture (mise en place de l'écran). */
    private val openingMs: Long = 1_500,
) {
    private var fromMessages = false
    private var inFeed = false
    private var shared = false
    private var sharedSinceMs = 0L
    private var lastItemIndex = -1

    fun apply(snapshot: ScreenSnapshot, detection: Detection, nowMs: Long): Detection {
        if (detection is Detection.ShortFeed) {
            if (!inFeed) {
                inFeed = true
                shared = fromMessages
                sharedSinceMs = nowMs
                lastItemIndex = -1
            }
            if (shared && nowMs - sharedSinceMs > maxSharedMs) shared = false
            return detection.copy(shared = shared)
        }
        // Volet des notifications, clavier… : ne changent pas d'où l'on vient.
        if (snapshot.packageName == null || snapshot.packageName in TRANSIENT_PACKAGES) return detection
        inFeed = false
        shared = false
        fromMessages = snapshot.packageName in rules.messagingPackages ||
            snapshot.viewIds.any { it in rules.messageViewIds }
        return detection
    }

    /**
     * Défilement dans le flux pendant une vidéo envoyée. Renvoie vrai si la vidéo envoyée est finie.
     *
     * Les applis ne donnent pas toutes la distance parcourue (Instagram envoie souvent 0). On ne
     * garde la vidéo envoyée que si le défilement est connu et petit (description, commentaires)
     * et que l'élément affiché n'a pas changé.
     *
     * @param deltaY distance verticale, 0 si inconnue
     * @param itemIndex premier élément visible de la liste, -1 si inconnu
     */
    fun onScroll(deltaY: Int, itemIndex: Int, screenHeight: Int, nowMs: Long): Boolean {
        if (!shared) return false
        if (nowMs - sharedSinceMs < openingMs) {
            if (itemIndex >= 0) lastItemIndex = itemIndex
            return false
        }
        val indexChanged = itemIndex >= 0 && lastItemIndex >= 0 && itemIndex != lastItemIndex
        if (itemIndex >= 0) lastItemIndex = itemIndex
        val small = deltaY != 0 && screenHeight > 0 && kotlin.math.abs(deltaY) < screenHeight / 2
        if (small && !indexChanged) return false
        shared = false
        return true
    }

    /** Enlève la marque « envoyé » d'une détection, une fois la vidéo envoyée finie. */
    fun end(detection: Detection): Detection {
        shared = false
        return if (detection is Detection.ShortFeed) detection.copy(shared = false) else detection
    }

    private companion object {
        val TRANSIENT_PACKAGES = setOf(DetectionRules.SYSTEM_UI_PACKAGE)
    }
}
