package app.antiscroll.data

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import app.antiscroll.core.ReleaseInfo
import app.antiscroll.core.UpdateController
import app.antiscroll.core.UpdatePlatform
import app.antiscroll.core.parseLatestRelease
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Seul accès réseau d'Antiscroll : demander à GitHub la dernière version publiée,
 * puis télécharger son APK si on choisit de mettre à jour. Aucune donnée n'est envoyée.
 */
class GithubUpdates(context: Context, private val installedVersion: String) : UpdatePlatform {
    private val app = context.applicationContext

    override suspend fun fetchLatest(): ReleaseInfo? = withContext(Dispatchers.IO) {
        val c = open(LATEST_URL).apply { setRequestProperty("Accept", "application/vnd.github+json") }
        try {
            if (c.responseCode != 200) null else parseLatestRelease(c.inputStream.bufferedReader().use { it.readText() })
        } finally {
            c.disconnect()
        }
    }

    override suspend fun download(release: ReleaseInfo, onProgress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        val dir = File(app.cacheDir, "updates").apply { deleteRecursively(); mkdirs() }
        val out = File(dir, "antiscroll-${release.version}.apk")
        val c = open(release.apkUrl).apply { readTimeout = 30_000 }
        try {
            if (c.responseCode != 200) throw IOException("HTTP ${c.responseCode}")
            val total = c.contentLengthLong.takeIf { it > 0 } ?: release.apkSize
            c.inputStream.use { input ->
                out.outputStream().use { output ->
                    val buf = ByteArray(64 * 1024)
                    var done = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        output.write(buf, 0, n)
                        done += n
                        if (total > 0) onProgress(done.toFloat() / total)
                    }
                }
            }
            out
        } finally {
            c.disconnect()
        }
    }

    override fun canInstall(): Boolean = app.packageManager.canRequestPackageInstalls()

    override fun openInstallPermission() {
        app.startActivity(
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${app.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    override fun install(apk: File) {
        val installer = app.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(app.packageName)
            if (Build.VERSION.SDK_INT >= 31) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("antiscroll.apk", 0, apk.length()).use { out ->
                apk.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            val callback = Intent(app, InstallResultReceiver::class.java)
            session.commit(PendingIntent.getBroadcast(app, id, callback, flags).intentSender)
        }
    }

    private fun open(url: String) = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 8_000
        readTimeout = 8_000
        instanceFollowRedirects = true
        setRequestProperty("User-Agent", "Antiscroll/$installedVersion")
    }

    companion object {
        const val LATEST_URL = "https://api.github.com/repos/TartexFumex/antiscroll/releases/latest"

        /** Un seul contrôleur pour tout le processus : survit à la rotation de l'écran. */
        @Volatile var controller: UpdateController? = null
    }
}

/** Reçoit la réponse d'Android à l'installation de la mise à jour. */
class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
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
