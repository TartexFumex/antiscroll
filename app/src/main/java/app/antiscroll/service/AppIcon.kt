package app.antiscroll.service

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

/**
 * Icône d'Antiscroll sur l'écran d'accueil du téléphone : normale, ou cadenas pendant un blocage.
 *
 * Android ne permet pas de changer l'icône d'une appli. Le manifeste déclare donc deux entrées
 * (`activity-alias`) vers la même activité, une par icône, dont une seule est active à la fois.
 */
class AppIcon(private val context: Context) {
    /** Dernière icône demandée, null tant qu'on n'a pas lu celle en place. */
    private var shown: Boolean? = null

    fun show(blocked: Boolean) {
        val current = shown ?: isBlockedShown()
        shown = blocked
        if (current == blocked) return
        val on = component(if (blocked) BLOCKED else NORMAL)
        val off = component(if (blocked) NORMAL else BLOCKED)
        val pm = context.packageManager
        // DONT_KILL_APP : sinon Android arrête l'appli, donc le service.
        if (Build.VERSION.SDK_INT >= 33) {
            pm.setComponentEnabledSettings(
                listOf(
                    PackageManager.ComponentEnabledSetting(on, ENABLED, PackageManager.DONT_KILL_APP),
                    PackageManager.ComponentEnabledSetting(off, DISABLED, PackageManager.DONT_KILL_APP),
                ),
            )
        } else {
            // La nouvelle d'abord : sans aucune entrée active, le lanceur retirerait l'appli.
            pm.setComponentEnabledSetting(on, ENABLED, PackageManager.DONT_KILL_APP)
            pm.setComponentEnabledSetting(off, DISABLED, PackageManager.DONT_KILL_APP)
        }
    }

    /** Antiscroll quitte l'écran. Service arrêté : rien n'est bloqué, et lui ne remettrait pas l'icône normale. */
    fun onAppHidden() {
        if (!LiveStatus.live.value.serviceRunning) show(blocked = false)
    }

    private fun isBlockedShown() =
        context.packageManager.getComponentEnabledSetting(component(BLOCKED)) == ENABLED

    private fun component(name: String) = ComponentName(context, name)

    companion object {
        /**
         * Noms des `activity-alias` du manifeste. Ne pas les renommer : les raccourcis déjà posés
         * sur l'écran d'accueil pointent vers eux.
         */
        const val NORMAL = "app.antiscroll.ui.MainActivity"
        const val BLOCKED = "app.antiscroll.ui.MainActivityBlocked"
        private const val ENABLED = PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        private const val DISABLED = PackageManager.COMPONENT_ENABLED_STATE_DISABLED
    }
}
