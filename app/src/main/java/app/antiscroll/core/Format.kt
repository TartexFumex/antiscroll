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

/** Ce que rapporte le mini-jeu, affiché au-dessus du bouton de l'écran de blocage. */
fun miniGameOfferText(cause: BlockReason, dailyCapMs: Long?): String = when (cause) {
    BlockReason.DAILY_CAP ->
        "Réussis le mini-jeu : ${formatGain(((dailyCapMs ?: 0L) * SessionTracker.DAY_BONUS_RATIO).toLong())} de plus aujourd'hui."
    else -> "Réussis le mini-jeu : ${(SessionTracker.PAUSE_CUT_RATIO * 100).toInt()} % d'attente en moins."
}
