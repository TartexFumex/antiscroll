package app.antiscroll.core

/** Les applis dont on surveille le flux de vidéos courtes. */
enum class MonitoredApp(
    val label: String,
    /** Nom du flux de vidéos courtes, tel qu'affiché dans l'appli : Shorts, Reels… */
    val feedLabel: String,
    /** Ce qui est surveillé, pour l'écran Apps. */
    val scopeLabel: String,
    val packages: Set<String>,
    /** Pendant une pause, les messages et le profil restent ouverts, le reste est fermé ([PauseGate]). */
    val messagesInPause: Boolean = false,
) {
    YOUTUBE("YouTube", "Shorts", "Shorts uniquement", setOf("com.google.android.youtube")),
    INSTAGRAM("Instagram", "Reels", "Reels uniquement", setOf("com.instagram.android"), messagesInPause = true),
    TIKTOK("TikTok", "TikTok", "Tout le fil", setOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill"));

    companion object {
        fun fromPackage(packageName: CharSequence?): MonitoredApp? {
            val p = packageName?.toString() ?: return null
            return entries.firstOrNull { p in it.packages }
        }
    }
}
