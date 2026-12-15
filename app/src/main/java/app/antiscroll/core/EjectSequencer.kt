package app.antiscroll.core

/** Geste système envoyé par le service d'accessibilité. */
enum class GlobalStep { BACK, HOME }

/** Un geste à faire [delayMs] après la décision de fermer le flux. */
data class TimedStep(val delayMs: Long, val step: GlobalStep)

/**
 * Mode classique, fin de session : fermer le flux avec [steps], puis afficher l'écran de
 * blocage [overlayDelayMs] après la décision (une fois les gestes faits, sinon l'écran de
 * blocage recevrait lui-même le « retour »).
 */
data class BlockPlan(val steps: List<TimedStep>, val overlayDelayMs: Long)

/**
 * Comment fermer un flux (mode hardcore, et fin de session en mode classique).
 *
 * Un retour direct à l'accueil laisse YouTube passer la vidéo en mode incrustation (popup).
 * On fait donc d'abord « retour », qui quitte le flux à l'intérieur de l'appli et arrête la
 * vidéo, puis « accueil » un peu plus tard pour fermer l'appli.
 * Tant que le flux reste à l'écran, la séquence n'est relancée qu'après [retryMs].
 */
class EjectSequencer(
    private val backToHomeMs: Long = 400,
    private val retryMs: Long = 1_500,
    private val overlayAfterHomeMs: Long = 300,
) {
    private var lastStartMs: Long? = null

    fun onEject(nowMs: Long, entered: Boolean): List<TimedStep> {
        val last = lastStartMs
        if (!entered && last != null && nowMs - last < retryMs) return emptyList()
        lastStartMs = nowMs
        return sequence()
    }

    /**
     * Mode classique : la session (ou la pause) bloque le flux. Si l'écran de blocage est déjà
     * affiché, rien à fermer : il suffit de le garder ([overlayShowing] → null). Sinon on quitte
     * d'abord le flux puis l'appli, comme en hardcore, pour que YouTube ne passe pas la vidéo
     * en popup. Pendant qu'une séquence est en cours, on n'en relance pas d'autre.
     */
    fun onBlock(nowMs: Long, overlayShowing: Boolean): BlockPlan? {
        if (overlayShowing) return null
        val last = lastStartMs
        if (last != null && nowMs - last < retryMs) return null
        lastStartMs = nowMs
        return BlockPlan(sequence(), backToHomeMs + overlayAfterHomeMs)
    }

    private fun sequence() = listOf(TimedStep(0, GlobalStep.BACK), TimedStep(backToHomeMs, GlobalStep.HOME))
}
