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
    /** Messageries : une vidéo ouverte depuis elles est une vidéo envoyée. */
    val messagingPackages: Set<String> = MESSAGING_PACKAGES,
    /** Identifiants de vues d'une conversation dans une appli surveillée (messages Instagram). */
    val messageViewIds: Set<String> = MESSAGE_VIEW_IDS,
    /** Écrans où défiler n'est pas du scroll de fil : stories, vidéo YouTube regardée. */
    val notFeedViewIds: Set<String> = NOT_FEED_VIEW_IDS,
    /**
     * Barre d'onglets du bas : un reel ouvert depuis un écran qui ne l'a pas (une conversation)
     * est une vidéo envoyée. Identifiants devinés, utilisés seulement une fois vus à l'écran.
     */
    val tabBarViewIds: Map<MonitoredApp, Set<String>> = TAB_BAR_VIEW_IDS,
    /** Liste des conversations Instagram. À part de [messageViewIds] : elle a la barre d'onglets, l'onglet Reels s'y ouvre. */
    val inboxViewIds: Set<String> = INBOX_VIEW_IDS,
    /** Profil Instagram. */
    val profileViewIds: Set<String> = PROFILE_VIEW_IDS,
    /** Onglets Instagram ouverts et fermés pendant une pause ([PauseGate]). */
    val pauseOpenTabIds: Set<String> = setOf("com.instagram.android:id/direct_tab", "com.instagram.android:id/profile_tab"),
    val pauseClosedTabIds: Set<String> = setOf(
        "com.instagram.android:id/feed_tab", "com.instagram.android:id/clips_tab", "com.instagram.android:id/search_tab",
    ),
) {
    /** Faut-il compter un défilement sur cet écran comme du scroll de fil ? */
    fun isScrollableFeedScreen(viewIds: Set<String>): Boolean =
        viewIds.none { it in notFeedViewIds || it in messageViewIds }

    companion object {
        /** Volet des notifications : il passe au premier plan sans qu'on quitte l'appli. */
        const val SYSTEM_UI_PACKAGE = "com.android.systemui"

        val MESSAGING_PACKAGES = setOf(
            "com.whatsapp", "com.whatsapp.w4b", "com.facebook.orca", "org.telegram.messenger",
            "org.thoughtcrime.securesms", "com.google.android.apps.messaging", "com.snapchat.android",
            "com.discord", "com.samsung.android.messaging",
        )
        val INBOX_VIEW_IDS = setOf(
            "com.instagram.android:id/direct_inbox_action_bar",
            // Identifiant deviné.
            "com.instagram.android:id/inbox_refreshable_thread_list_recyclerview",
        )
        val PROFILE_VIEW_IDS = setOf(
            "com.instagram.android:id/profile_tab_layout",
            "com.instagram.android:id/profile_viewpager",
            "com.instagram.android:id/row_profile_header_imageview_frame_layout",
        )
        val NOT_FEED_VIEW_IDS = INBOX_VIEW_IDS + setOf(
            // Stories Instagram (appelées « reel » dans le code d'Instagram).
            "com.instagram.android:id/reel_viewer_root",
            "com.instagram.android:id/reel_viewer_media_container",
            "com.instagram.android:id/reel_viewer_texture_view",
            // Vidéo YouTube en cours (commentaires, description).
            "com.google.android.youtube:id/watch_player",
            "com.google.android.youtube:id/player_view",
        )
        val TAB_BAR_VIEW_IDS = mapOf(
            MonitoredApp.INSTAGRAM to setOf(
                "com.instagram.android:id/tab_bar",
                "com.instagram.android:id/feed_tab",
                "com.instagram.android:id/clips_tab",
                "com.instagram.android:id/direct_tab",
                "com.instagram.android:id/search_tab",
                "com.instagram.android:id/profile_tab",
            ),
        )
        val MESSAGE_VIEW_IDS = setOf(
            "com.instagram.android:id/direct_thread_header",
            "com.instagram.android:id/direct_thread_view",
            "com.instagram.android:id/row_thread_composer_edittext",
            "com.instagram.android:id/message_list",
        )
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
