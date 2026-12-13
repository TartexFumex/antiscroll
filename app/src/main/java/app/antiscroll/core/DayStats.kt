package app.antiscroll.core

/** Temps de vidéos courtes et blocages d'une journée. */
data class DayStats(
    val epochDay: Long,
    val byApp: Map<MonitoredApp, Long> = emptyMap(),
    val blocks: Int = 0,
) {
    val totalMs: Long get() = byApp.values.sum()

    companion object {
        /** "20435|YOUTUBE=1260000,INSTAGRAM=1020000|3" */
        fun encode(d: DayStats): String =
            "${d.epochDay}|" + d.byApp.entries.sortedBy { it.key.ordinal }.joinToString(",") { "${it.key.name}=${it.value}" } + "|${d.blocks}"

        fun decode(s: String): DayStats? {
            val parts = s.split('|')
            if (parts.size != 3) return null
            val day = parts[0].toLongOrNull() ?: return null
            val blocks = parts[2].toIntOrNull() ?: return null
            val byApp = parts[1].split(',').filter { it.isNotBlank() }.mapNotNull { kv ->
                val (k, v) = kv.split('=').takeIf { it.size == 2 } ?: return@mapNotNull null
                val app = MonitoredApp.entries.firstOrNull { it.name == k } ?: return@mapNotNull null
                app to (v.toLongOrNull() ?: return@mapNotNull null)
            }.toMap()
            return DayStats(day, byApp, blocks)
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
