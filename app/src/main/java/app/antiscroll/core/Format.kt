package app.antiscroll.core

/** 305 000 ms -> "5:05" */
fun formatCountdown(ms: Long): String {
    val total = ((ms.coerceAtLeast(0) + 999) / 1000)
    return "${total / 60}:${(total % 60).toString().padStart(2, '0')}"
}

/** 2 280 000 ms -> "38 min" ; < 1 min -> "0 min" */
fun formatMinutes(ms: Long): String = "${ms.coerceAtLeast(0) / Limits.MINUTE} min"
