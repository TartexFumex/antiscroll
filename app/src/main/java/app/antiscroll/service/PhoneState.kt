package app.antiscroll.service

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.PowerManager

/** État du téléphone utile au service, lu sans aucune autorisation. */
internal class PhoneState(private val context: Context) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val power = context.getSystemService(PowerManager::class.java)

    /** Écrans d'accueil installés (One UI, Pixel Launcher…). */
    val homePackages: Set<String> by lazy {
        context.packageManager
            .queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_ALL)
            .map { it.activityInfo.packageName }.toSet()
    }

    /** Un appel sonne. Un téléphone en silencieux peut ne pas l'annoncer. */
    val isRinging: Boolean get() = audio.mode == AudioManager.MODE_RINGTONE

    val isScreenOn: Boolean get() = power.isInteractive
}
