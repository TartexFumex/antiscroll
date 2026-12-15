package app.antiscroll.core.puzzle

import app.antiscroll.core.MonitoredApp

/**
 * Mode jeu (option du mode hardcore) : après une fermeture, toutes les applis surveillées sont
 * verrouillées ensemble jusqu'à ce qu'une série de casse-têtes soit réussie.
 *
 * Le verrou ne prend effet qu'après [settleMs], le temps que les gestes « retour » puis
 * « accueil » de la fermeture soient faits : sinon le jeu s'afficherait par-dessus l'appli
 * en train de se fermer et recevrait lui-même ces gestes.
 */
class PuzzleLock(private val settleMs: Long = 1_000) {
    private var lockedFromMs: Long? = null

    val isLocked: Boolean get() = lockedFromMs != null

    /** Le mode hardcore vient de fermer un flux ou le fil d'accueil. */
    fun onHardcoreClose(nowMs: Long, gameEnabled: Boolean) {
        if (gameEnabled && lockedFromMs == null) lockedFromMs = nowMs + settleMs
    }

    /** Faut-il afficher le jeu devant l'appli [app] au premier plan (null = pas une appli surveillée) ? */
    fun shouldShowGame(nowMs: Long, app: MonitoredApp?, gameEnabled: Boolean, hardcore: Boolean): Boolean {
        if (!gameEnabled || !hardcore) {
            lockedFromMs = null
            return false
        }
        val from = lockedFromMs ?: return false
        return app != null && nowMs >= from
    }

    /** Série réussie : toutes les applis se rouvrent. */
    fun unlock() {
        lockedFromMs = null
    }
}
