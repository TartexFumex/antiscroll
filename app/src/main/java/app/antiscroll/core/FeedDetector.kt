package app.antiscroll.core

/** Ce que le service voit de l'écran, sans aucun texte ni contenu. */
data class ScreenSnapshot(
    val packageName: String?,
    val viewIds: Set<String> = emptySet(),
    /** Une vue défilante verticale occupe presque tout l'écran (heuristique de secours). */
    val fullScreenVerticalPager: Boolean = false,
)

sealed interface Detection {
    /** Appli non surveillée (ou désactivée dans les réglages). */
    data object Ignored : Detection

    /** Appli surveillée, mais pas dans le flux de vidéos courtes (recherche, messages…). */
    data class OtherScreen(val app: MonitoredApp) : Detection

    /**
     * Dans le flux de vidéos courtes : le temps compte.
     * [shared] : vidéo ouverte depuis une conversation (reel envoyé), tant qu'on n'a pas swipé.
     */
    data class ShortFeed(val app: MonitoredApp, val shared: Boolean = false) : Detection
}

val Detection.app: MonitoredApp?
    get() = when (this) {
        Detection.Ignored -> null
        is Detection.OtherScreen -> app
        is Detection.ShortFeed -> app
    }

class FeedDetector(private val rules: DetectionRules = DetectionRules.DEFAULT) {

    fun detect(snapshot: ScreenSnapshot, enabledApps: Set<MonitoredApp>): Detection {
        val app = MonitoredApp.fromPackage(snapshot.packageName) ?: return Detection.Ignored
        if (app !in enabledApps) return Detection.Ignored
        if (app in rules.wholeAppIsFeed) return Detection.ShortFeed(app)

        val ids = rules.feedViewIds[app].orEmpty()
        if (snapshot.viewIds.any { it in ids }) return Detection.ShortFeed(app)
        if (snapshot.fullScreenVerticalPager && app in rules.fallbackAllowed) {
            return Detection.ShortFeed(app)
        }
        return Detection.OtherScreen(app)
    }

    /**
     * Heuristique de secours : un pager vertical plein écran qui défile vers le bas.
     * Seuls les ViewPager comptent : l'accueil de YouTube est une grande RecyclerView
     * défilante et ne doit pas passer pour un flux de Shorts.
     */
    fun isShortsPager(className: String?, heightPx: Int, screenHeight: Int, canScrollDown: Boolean): Boolean =
        canScrollDown && screenHeight > 0 && heightPx >= screenHeight * 0.85 &&
            className.orEmpty().contains("ViewPager")

    /**
     * Un défilement vertical d'au moins la moitié de l'écran = on passe à la vidéo suivante.
     * Les petits défilements (commentaires, description) ne comptent pas.
     */
    fun isVideoSwipe(scrollDeltaY: Int, screenHeight: Int): Boolean =
        screenHeight > 0 && kotlin.math.abs(scrollDeltaY) >= screenHeight / 2
}
