package app.antiscroll.service

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import app.antiscroll.core.FeedDetector
import app.antiscroll.core.ScreenSnapshot

/**
 * Transforme l'arbre d'accessibilité de l'écran en [ScreenSnapshot] : identifiants de vues et
 * présence d'un pager vertical plein écran. Ne lit jamais le texte affiché.
 */
internal class ScreenReader(private val detector: FeedDetector) {

    /**
     * Parcours en largeur, borné à [MAX_NODES] nœuds pour rester rapide sur les écrans chargés.
     * Les nœuds invisibles sont ignorés : un écran gardé en arrière-plan (ex. Shorts après
     * « retour ») reste dans l'arbre, et l'accueil de YouTube passerait sinon pour un flux.
     */
    fun read(root: AccessibilityNodeInfo, packageName: String?, screenHeight: Int): ScreenSnapshot {
        val ids = HashSet<String>()
        val selected = HashSet<String>()
        var pager = false
        val queue = ArrayDeque<AccessibilityNodeInfo>().apply { add(root) }
        val bounds = Rect()
        var visited = 0
        while (queue.isNotEmpty() && visited < MAX_NODES) {
            val node = queue.removeFirst()
            visited++
            if (!node.isVisibleToUser) continue
            node.viewIdResourceName?.let {
                ids += it
                if (node.isSelected) selected += it
            }
            if (!pager && node.isScrollable && screenHeight > 0) {
                node.getBoundsInScreen(bounds)
                pager = detector.isShortsPager(
                    node.className?.toString(), bounds.height(), screenHeight,
                    node.actionList.any { it.id == android.R.id.accessibilityActionScrollDown },
                )
            }
            for (i in 0 until node.childCount) node.getChild(i)?.let(queue::add)
        }
        return ScreenSnapshot(packageName, ids, pager, selected)
    }

    private companion object {
        const val MAX_NODES = 400
    }
}
