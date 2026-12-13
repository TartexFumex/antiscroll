package app.antiscroll.core

/** Les applis dont on surveille le flux de vidéos courtes. */
enum class MonitoredApp(val label: String, val packages: Set<String>) {
    YOUTUBE("YouTube", setOf("com.google.android.youtube")),
    INSTAGRAM("Instagram", setOf("com.instagram.android")),
    TIKTOK("TikTok", setOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill"));

    companion object {
        fun fromPackage(packageName: CharSequence?): MonitoredApp? {
            val p = packageName?.toString() ?: return null
            return entries.firstOrNull { p in it.packages }
        }
    }
}
