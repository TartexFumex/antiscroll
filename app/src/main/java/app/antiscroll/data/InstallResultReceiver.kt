package app.antiscroll.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build

/**
 * Reçoit la réponse d'Android à l'installation de la mise à jour lancée par [GithubUpdates.install]
 * et la transmet au contrôleur de mise à jour. Déclaré dans le manifeste.
 */
class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            // Android demande une confirmation à l'utilisateur : on affiche son écran.
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val confirm = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                else intent.getParcelableExtra(Intent.EXTRA_INTENT)
                confirm?.let { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
            PackageInstaller.STATUS_SUCCESS -> GithubUpdates.controller?.onInstallResult(null)
            PackageInstaller.STATUS_FAILURE_ABORTED -> GithubUpdates.controller?.onInstallResult("Installation annulée.")
            PackageInstaller.STATUS_FAILURE_CONFLICT, PackageInstaller.STATUS_FAILURE_INCOMPATIBLE ->
                GithubUpdates.controller?.onInstallResult("Installation impossible : cette version n'est pas signée comme celle du téléphone.")
            else -> GithubUpdates.controller?.onInstallResult("L'installation a échoué (code $status).")
        }
    }
}
