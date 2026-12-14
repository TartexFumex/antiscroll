package app.antiscroll.core

/** Geste système envoyé par le service d'accessibilité. */
enum class GlobalStep { BACK, HOME }

/** Un geste à faire [delayMs] après la décision de fermer le flux. */
data class TimedStep(val delayMs: Long, val step: GlobalStep)

/**
 * Comment fermer un flux en mode hardcore.
 *
 * Un retour direct à l'accueil laisse YouTube passer la vidéo en mode incrustation (popup).
 * On fait donc d'abord « retour », qui quitte le flux à l'intérieur de l'appli et arrête la
 * vidéo, puis « accueil » un peu plus tard pour fermer l'appli.
 * Tant que le flux reste à l'écran, la séquence n'est relancée qu'après [retryMs].
 */
class EjectSequencer(
    private val backToHomeMs: Long = 400,
    private val retryMs: Long = 1_500,
) {
    private var lastStartMs: Long? = null

    fun onEject(nowMs: Long, entered: Boolean): List<TimedStep> {
        val last = lastStartMs
        if (!entered && last != null && nowMs - last < retryMs) return emptyList()
        lastStartMs = nowMs
        return listOf(TimedStep(0, GlobalStep.BACK), TimedStep(backToHomeMs, GlobalStep.HOME))
    }
}
