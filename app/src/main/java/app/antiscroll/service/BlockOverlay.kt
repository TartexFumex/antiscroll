package app.antiscroll.service

import android.accessibilityservice.AccessibilityService
import app.antiscroll.core.BlockReason
import app.antiscroll.core.MonitoredApp
import app.antiscroll.core.puzzle.Difficulty
import app.antiscroll.core.puzzle.PuzzleKind
import app.antiscroll.core.puzzle.PuzzleRules
import app.antiscroll.ui.BlockScreen
import app.antiscroll.ui.PuzzleGameScreen

/**
 * Écran de blocage plein écran affiché par le service d'accessibilité, par-dessus l'appli bloquée.
 *
 * Mode classique : le bouton « Mini-jeu » remplace l'écran de blocage par les casse-têtes dans la
 * même fenêtre. Série réussie : [onMiniGameWon] (le service décide du gain). « Retour à la pause »
 * ou la touche retour ramène à l'écran de blocage.
 */
class BlockOverlay(private val service: AccessibilityService, private val onMiniGameWon: () -> Unit) {
    private val window = OverlayWindow(service)
    private var shownUntil: Long? = null
    private var inGame = false
    /** Quand l'écran de blocage est apparu (horloge du service). */
    var shownAtMs = 0L
        private set
    /** Dernier écran de blocage demandé, pour y revenir depuis le mini-jeu. */
    private var lastBlock: BlockContent? = null

    /** Ce que montre l'écran de blocage. [miniGame] = texte de l'offre, null sans mini-jeu. */
    data class BlockContent(
        val untilMs: Long,
        val reason: BlockReason,
        val app: MonitoredApp,
        val todayMs: Long,
        val totalMs: Long,
        val miniGame: String?,
        val difficulty: Difficulty,
        val kinds: Set<PuzzleKind> = PuzzleKind.ALL,
        val notice: String? = null,
    )

    val isShowing get() = window.isShowing
    /** Un mini-jeu est en cours dans la fenêtre. */
    val isPlaying get() = window.isShowing && inGame
    /** Écran de blocage affiché (ou sous le mini-jeu), null si rien n'est affiché. */
    val current: BlockContent? get() = lastBlock

    /** Affiche [content] ; sans effet si cette pause est déjà affichée (écran de blocage ou mini-jeu), sauf [force]. */
    fun show(content: BlockContent, nowMs: Long, force: Boolean = false) {
        if (!force && window.isShowing && shownUntil == content.untilMs) return
        if (!window.isShowing) shownAtMs = nowMs
        shownUntil = content.untilMs
        lastBlock = content
        inGame = false
        window.show(onBack = ::goHome) {
            BlockScreen(
                untilMs = content.untilMs,
                reason = content.reason,
                app = content.app,
                todayMs = content.todayMs,
                onHome = ::goHome,
                totalMs = content.totalMs,
                miniGameText = content.miniGame,
                onMiniGame = { showGame(content) },
                notice = content.notice,
            )
        }
    }

    private fun showGame(content: BlockContent) {
        val back = { lastBlock?.let { show(it, shownAtMs, force = true) } ?: Unit }
        inGame = true
        window.show(onBack = back) {
            PuzzleGameScreen(
                rules = PuzzleRules(content.difficulty, content.kinds),
                onUnlocked = onMiniGameWon,
                onHome = back,
                homeLabel = "Retour à la pause",
                header = "Mini-jeu",
            )
        }
    }

    fun goHome() {
        hide()
        service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
    }

    fun hide() {
        window.hide()
        shownUntil = null
        lastBlock = null
    }
}
