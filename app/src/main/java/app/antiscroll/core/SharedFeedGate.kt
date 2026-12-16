package app.antiscroll.core

/**
 * Laisse regarder une vidéo envoyée en message.
 *
 * Un flux ouvert juste après une conversation (messages Instagram, WhatsApp, Messenger…) est
 * marqué « envoyé ». Comme les identifiants des conversations Instagram sont devinés, un reel
 * ouvert depuis un écran sans barre d'onglets en bas (une conversation l'est) l'est aussi, mais
 * seulement si cette barre a déjà été vue : ses identifiants sont alors confirmés. L'onglet
 * Reels et un reel ouvert depuis le fil viennent d'un écran avec la barre : ils restent fermés. Il le reste jusqu'au premier défilement dans le flux, ou au plus
 * [maxSharedMs] : à partir de là, c'est de nouveau du scroll et les règles normales s'appliquent.
 */
class SharedFeedGate(
    private val rules: DetectionRules = DetectionRules.DEFAULT,
    private val maxSharedMs: Long = 3 * Limits.MINUTE,
    /** Défilements ignorés juste après l'ouverture (mise en place de l'écran). */
    private val openingMs: Long = 1_500,
) {
    private var fromMessages = false
    private var fromScreenWithoutTabs = false
    private val tabBarSeen = HashSet<MonitoredApp>()
    private var inFeed = false
    private var shared = false
    private var sharedSinceMs = 0L
    private var lastItemIndex = -1
    private var lastOffset: Int? = null

    fun apply(snapshot: ScreenSnapshot, detection: Detection, nowMs: Long): Detection {
        if (detection is Detection.ShortFeed) {
            if (!inFeed) {
                inFeed = true
                shared = fromMessages || (fromScreenWithoutTabs && detection.app in tabBarSeen)
                sharedSinceMs = nowMs
                lastItemIndex = -1
                lastOffset = null
            }
            if (shared && nowMs - sharedSinceMs > maxSharedMs) shared = false
            return detection.copy(shared = shared)
        }
        // Volet des notifications, clavier… : ne changent pas d'où l'on vient.
        if (snapshot.packageName == null || snapshot.packageName in TRANSIENT_PACKAGES) return detection
        inFeed = false
        shared = false
        val app = MonitoredApp.fromPackage(snapshot.packageName)
        val tabs = app?.let { rules.tabBarViewIds[it] }
        fromScreenWithoutTabs = if (tabs == null) false else {
            val hasTabs = snapshot.viewIds.any { it in tabs }
            if (hasTabs) tabBarSeen += app
            !hasTabs
        }
        fromMessages = snapshot.packageName in rules.messagingPackages ||
            snapshot.viewIds.any { it in rules.messageViewIds }
        return detection
    }

    /**
     * Défilement dans le flux pendant une vidéo envoyée. Renvoie vrai si la vidéo envoyée est finie.
     *
     * Instagram envoie aussi des défilements sans que rien ne bouge (lecture de la vidéo, mise en
     * page), le plus souvent sans distance. On garde donc la vidéo envoyée tant que l'élément
     * affiché n'a pas changé et que la vidéo n'a pas glissé d'un quart d'écran. Sans aucune
     * information (ni position, ni distance), un défilement la termine.
     *
     * @param deltaY distance verticale, 0 si inconnue
     * @param itemIndex premier élément visible de la liste, -1 si inconnu
     * @param offset haut du premier élément visible à l'écran (px), null si inconnu
     */
    fun onScroll(deltaY: Int, itemIndex: Int, screenHeight: Int, nowMs: Long, offset: Int? = null): Boolean {
        if (!shared) return false
        val previousIndex = lastItemIndex
        val previousOffset = lastOffset
        if (itemIndex >= 0) lastItemIndex = itemIndex
        if (offset != null) lastOffset = offset
        if (nowMs - sharedSinceMs < openingMs) return false
        val indexChanged = itemIndex >= 0 && previousIndex >= 0 && itemIndex != previousIndex
        val bigSwipe = screenHeight > 0 && kotlin.math.abs(deltaY) >= screenHeight / 2
        val slid = offset != null && previousOffset != null && screenHeight > 0 &&
            kotlin.math.abs(offset - previousOffset) >= screenHeight / 4
        val known = itemIndex >= 0 || deltaY != 0 || offset != null
        if (known && !indexChanged && !bigSwipe && !slid) return false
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
