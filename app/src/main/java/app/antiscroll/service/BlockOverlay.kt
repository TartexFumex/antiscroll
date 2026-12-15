package app.antiscroll.service

import android.accessibilityservice.AccessibilityService
import app.antiscroll.core.BlockReason
import app.antiscroll.core.MonitoredApp
import app.antiscroll.ui.BlockScreen

/** Écran de blocage plein écran affiché par le service d'accessibilité, par-dessus l'appli bloquée. */
class BlockOverlay(private val service: AccessibilityService) {
    private val window = OverlayWindow(service)
    private var shownUntil: Long? = null

    val isShowing get() = window.isShowing

    fun show(untilMs: Long, reason: BlockReason, app: MonitoredApp, todayMs: Long) {
        if (window.isShowing && shownUntil == untilMs) return
        shownUntil = untilMs
        window.show(onBack = ::goHome) {
            BlockScreen(untilMs = untilMs, reason = reason, app = app, todayMs = todayMs, onHome = ::goHome)
        }
    }

    fun goHome() {
        hide()
        service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
    }

    fun hide() {
        window.hide()
        shownUntil = null
    }
}
