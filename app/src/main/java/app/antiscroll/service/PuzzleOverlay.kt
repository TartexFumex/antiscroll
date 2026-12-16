package app.antiscroll.service

import android.accessibilityservice.AccessibilityService
import app.antiscroll.core.puzzle.Difficulty
import app.antiscroll.core.puzzle.PuzzleKind
import app.antiscroll.core.puzzle.PuzzleRules
import app.antiscroll.ui.PuzzleGameScreen

/**
 * Mode jeu : casse-têtes plein écran devant une appli surveillée verrouillée.
 * Série réussie : [onUnlocked], puis l'écran disparaît et l'appli est utilisable.
 */
class PuzzleOverlay(private val service: AccessibilityService, private val onUnlocked: () -> Unit) {
    private val window = OverlayWindow(service)

    val isShowing get() = window.isShowing

    fun show(difficulty: Difficulty, kinds: Set<PuzzleKind>) {
        if (window.isShowing) return
        window.show(onBack = ::goHome) {
            PuzzleGameScreen(
                rules = PuzzleRules(difficulty, kinds),
                onUnlocked = {
                    onUnlocked()
                    hide()
                },
                onHome = ::goHome,
            )
        }
    }

    fun goHome() {
        hide()
        service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
    }

    fun hide() = window.hide()
}
