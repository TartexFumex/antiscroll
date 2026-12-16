package app.antiscroll.core

/** Temps de vidéos courtes et blocages d'une journée. */
data class DayStats(
    val epochDay: Long,
    val byApp: Map<MonitoredApp, Long> = emptyMap(),
    val blocks: Int = 0,
    /** Temps gagné aux mini-jeux ce jour-là, ajouté au plafond quotidien. */
    val bonusMs: Long = 0,
) {
    val totalMs: Long get() = byApp.values.sum()

    companion object {
        /** "20435|YOUTUBE=1260000,INSTAGRAM=1020000|3", plus "|90000" si du temps a été gagné aux mini-jeux. */
        fun encode(d: DayStats): String =
            "${d.epochDay}|" + d.byApp.entries.sortedBy { it.key.ordinal }.joinToString(",") { "${it.key.name}=${it.value}" } + "|${d.blocks}" +
                (if (d.bonusMs > 0) "|${d.bonusMs}" else "")

        fun decode(s: String): DayStats? {
            val parts = s.split('|')
            if (parts.size != 3 && parts.size != 4) return null
            val day = parts[0].toLongOrNull() ?: return null
            val blocks = parts[2].toIntOrNull() ?: return null
            val byApp = parts[1].split(',').filter { it.isNotBlank() }.mapNotNull { kv ->
                val (k, v) = kv.split('=').takeIf { it.size == 2 } ?: return@mapNotNull null
                val app = MonitoredApp.entries.firstOrNull { it.name == k } ?: return@mapNotNull null
                app to (v.toLongOrNull() ?: return@mapNotNull null)
            }.toMap()
            val bonus = if (parts.size == 4) parts[3].toLongOrNull() ?: return null else 0L
            return DayStats(day, byApp, blocks, bonus)
        }
    }
}

/** Les 7 derniers jours, du plus ancien à aujourd'hui inclus ; jours manquants à zéro. */
fun lastSevenDays(history: Collection<DayStats>, today: Long): List<DayStats> {
    val byDay = history.associateBy { it.epochDay }
    return (today - 6..today).map { byDay[it] ?: DayStats(it) }
}

/** Ne garde que les [keep] derniers jours, pour borner le stockage. */
fun pruneHistory(history: Collection<DayStats>, today: Long, keep: Int = 30): List<DayStats> =
    history.filter { it.epochDay > today - keep && it.epochDay <= today }.sortedBy { it.epochDay }

/** Ce que l'écran d'accueil affiche : la journée en cours et les 7 derniers jours. */
data class TodayView(val today: TrackerState, val week: List<DayStats>)

/**
 * Fusionne l'état en direct du service et l'historique enregistré.
 *
 * Le direct ([live]) prime quand il concerne bien aujourd'hui. Sinon (service arrêté, ou pas
 * encore relu ses stats après un redémarrage), on affiche la dernière sauvegarde du jour.
 */
fun todayView(live: TrackerState, history: Collection<DayStats>, today: Long): TodayView {
    val liveDay = live.toDayStats()?.takeIf { it.epochDay == today }
    val savedDay = history.find { it.epochDay == today }
    val week = lastSevenDays(history.filter { it.epochDay != today } + listOfNotNull(liveDay ?: savedDay), today)
    val todayState = if (liveDay != null) live else live.copy(
        todayMs = savedDay?.totalMs ?: 0,
        todayByApp = savedDay?.byApp.orEmpty(),
        blocksToday = savedDay?.blocks ?: 0,
        dailyBonusMs = savedDay?.bonusMs ?: 0,
    )
    return TodayView(todayState, week)
}
