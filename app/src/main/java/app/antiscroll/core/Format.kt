package app.antiscroll.core

/** 305 000 ms -> "5:05" */
fun formatCountdown(ms: Long): String {
    val total = ((ms.coerceAtLeast(0) + 999) / 1000)
    return "${total / 60}:${(total % 60).toString().padStart(2, '0')}"
}

/** 2 280 000 ms -> "38 min" ; < 1 min -> "0 min" */
/** Durée courte d'un réglage : « 30 s », « 1 min », « 1 min 30 ». */
fun formatShortDuration(seconds: Int): String = when {
    seconds < 60 -> "$seconds s"
    seconds % 60 == 0 -> "${seconds / 60} min"
    else -> "${seconds / 60} min ${seconds % 60}"
}

fun formatMinutes(ms: Long): String = "${ms.coerceAtLeast(0) / Limits.MINUTE} min"

/** Texte de l'alerte à 80 % : « Plus que 4 min de Reels avant la pause. » */
fun warningText(remainingMs: Long, app: MonitoredApp): String {
    val min = ((remainingMs.coerceAtLeast(0) + Limits.MINUTE - 1) / Limits.MINUTE).coerceAtLeast(1)
    return "Plus que $min min de ${app.feedLabel} avant la pause."
}

/** Titre de l'écran de blocage : « 20 min de Reels aujourd'hui. » */
fun blockSubtitle(todayMs: Long, app: MonitoredApp): String =
    "${formatMinutes(todayMs)} de ${app.feedLabel} aujourd'hui."

/** Temps gagné aux mini-jeux : « 30 s », « 3 min », « 1 min 30 ». */
fun formatGain(ms: Long): String = formatShortDuration(((ms.coerceAtLeast(0) + 500) / 1000).toInt())

/** Offre du mini-jeu, affichée au-dessus du bouton de l'écran de blocage (sans chiffres, voulu par Matthieu). */
const val MINI_GAME_OFFER = "Réussis le mini-jeu pour gagner un peu de temps."

/** Message après une série réussie. */
const val MINI_GAME_WON = "Bravo, tu as gagné un peu de temps."

/** Temps de réaction : « 0,32 s ». */
fun formatReaction(ms: Long): String {
    val hundredths = (ms.coerceAtLeast(0) + 5) / 10
    return "${hundredths / 100},${(hundredths % 100).toString().padStart(2, '0')} s"
}
