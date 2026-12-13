package app.antiscroll.core

data class Limits(
    val sessionMaxMs: Long = 20 * MINUTE,
    val cooldownMs: Long = 5 * MINUTE,
    /** Plafond quotidien, ou null pour aucun. */
    val dailyCapMs: Long? = null,
    val warnEnabled: Boolean = true,
    val warnRatio: Double = 0.8,
    /** Une sortie du flux plus courte que ça ne remet pas la session à zéro. */
    val graceMs: Long = 2 * MINUTE,
) {
    companion object {
        const val SECOND = 1_000L
        const val MINUTE = 60 * SECOND
    }
}
