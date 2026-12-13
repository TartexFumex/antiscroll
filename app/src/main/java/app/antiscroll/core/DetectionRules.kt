package app.antiscroll.core

/**
 * Règles de reconnaissance du flux de vidéos courtes.
 *
 * Les identifiants de vues viennent des applis elles-mêmes et peuvent changer
 * lors de leurs mises à jour : ils sont regroupés ici pour être corrigés facilement.
 */
data class DetectionRules(
    /** Identifiants de vues qui signalent le lecteur vertical (Shorts, Reels). */
    val feedViewIds: Map<MonitoredApp, Set<String>>,
    /** Applis entièrement constituées d'un flux (TikTok). */
    val wholeAppIsFeed: Set<MonitoredApp>,
    /** Applis pour lesquelles l'heuristique « pager vertical plein écran » est autorisée. */
    val fallbackAllowed: Set<MonitoredApp>,
) {
    companion object {
        val DEFAULT = DetectionRules(
            feedViewIds = mapOf(
                MonitoredApp.YOUTUBE to setOf(
                    "com.google.android.youtube:id/reel_recycler",
                    "com.google.android.youtube:id/reel_player_page_container",
                    "com.google.android.youtube:id/reel_watch_player",
                ),
                MonitoredApp.INSTAGRAM to setOf(
                    "com.instagram.android:id/clips_viewer_view_pager",
                    "com.instagram.android:id/clips_viewer_container",
                    "com.instagram.android:id/clips_video_container",
                ),
            ),
            wholeAppIsFeed = setOf(MonitoredApp.TIKTOK),
            fallbackAllowed = setOf(MonitoredApp.YOUTUBE, MonitoredApp.INSTAGRAM),
        )
    }
}
