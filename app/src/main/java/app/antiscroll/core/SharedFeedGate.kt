package app.antiscroll.core

/**
 * Laisse regarder une vidéo envoyée en message.
 *
 * Un flux ouvert juste après une conversation (messages Instagram, WhatsApp, Messenger…) est
 * marqué « envoyé ». Il le reste jusqu'au premier swipe vers la vidéo suivante : à partir de là,
 * c'est de nouveau du scroll et les règles normales s'appliquent.
 */
class SharedFeedGate(private val rules: DetectionRules = DetectionRules.DEFAULT) {
    private var fromMessages = false
    private var inFeed = false
    private var shared = false

    fun apply(snapshot: ScreenSnapshot, detection: Detection): Detection {
        if (detection is Detection.ShortFeed) {
            if (!inFeed) {
                inFeed = true
                shared = fromMessages
            }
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

    /** Swipe vers la vidéo suivante : la vidéo envoyée est finie. */
    fun onVideoSwipe(detection: Detection): Detection {
        shared = false
        return if (detection is Detection.ShortFeed) detection.copy(shared = false) else detection
    }

    private companion object {
        val TRANSIENT_PACKAGES = setOf("com.android.systemui")
    }
}
