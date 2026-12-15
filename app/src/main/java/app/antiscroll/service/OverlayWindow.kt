package app.antiscroll.service

import android.accessibilityservice.AccessibilityService
import android.graphics.PixelFormat
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner

/**
 * Fenêtre Compose plein écran posée par le service d'accessibilité par-dessus l'appli au premier plan.
 * Utilisée par l'écran de blocage ([BlockOverlay]) et par le mode jeu ([PuzzleOverlay]).
 */
class OverlayWindow(private val service: AccessibilityService) {
    private val wm = service.getSystemService(WindowManager::class.java)
    private var root: FrameLayout? = null
    private var owner: OverlayOwner? = null

    val isShowing get() = root != null

    /** Affiche [content] ; la touche « retour » appelle [onBack]. */
    fun show(onBack: () -> Unit, content: @Composable () -> Unit) {
        hide()
        val o = OverlayOwner().also { owner = it }
        val frame = object : FrameLayout(service) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                if (event.keyCode == KeyEvent.KEYCODE_BACK) {
                    if (event.action == KeyEvent.ACTION_UP) onBack()
                    return true
                }
                return super.dispatchKeyEvent(event)
            }
        }
        frame.setViewTreeLifecycleOwner(o)
        frame.setViewTreeSavedStateRegistryOwner(o)
        frame.addView(ComposeView(service).apply { setContent(content) })
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.OPAQUE,
        )
        wm.addView(frame, params)
        root = frame
    }

    fun hide() {
        root?.let { runCatching { wm.removeView(it) } }
        owner?.destroy()
        root = null
        owner = null
    }

    private class OverlayOwner : LifecycleOwner, SavedStateRegistryOwner {
        private val registry = LifecycleRegistry(this)
        private val ssrc = SavedStateRegistryController.create(this)
        override val lifecycle: Lifecycle get() = registry
        override val savedStateRegistry: SavedStateRegistry get() = ssrc.savedStateRegistry

        init {
            ssrc.performRestore(null)
            registry.currentState = Lifecycle.State.RESUMED
        }

        fun destroy() { registry.currentState = Lifecycle.State.DESTROYED }
    }
}
