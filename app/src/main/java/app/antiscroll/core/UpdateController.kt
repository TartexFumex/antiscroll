package app.antiscroll.core

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

/** Ce que la bannière de mise à jour affiche. */
sealed interface UpdateState {
    data object None : UpdateState
    data class Available(val release: ReleaseInfo) : UpdateState
    data class Downloading(val release: ReleaseInfo, val progress: Float) : UpdateState
    /** Android doit d'abord autoriser Antiscroll à installer des applis. */
    data class NeedsPermission(val release: ReleaseInfo, val apk: File) : UpdateState
    /** Android affiche sa confirmation d'installation. */
    data class Installing(val release: ReleaseInfo, val apk: File) : UpdateState
    data class Failed(val release: ReleaseInfo, val message: String) : UpdateState
}

/** Accès réseau et système, remplaçables dans les tests. */
interface UpdatePlatform {
    suspend fun fetchLatest(): ReleaseInfo?
    suspend fun download(release: ReleaseInfo, onProgress: (Float) -> Unit): File
    fun canInstall(): Boolean
    fun openInstallPermission()
    fun install(apk: File)
}

/**
 * Vérifie les mises à jour UNIQUEMENT quand on ouvre l'appli (pas de tâche de fond,
 * pas de notification) et pilote le téléchargement puis l'installation.
 */
class UpdateController(
    private val platform: UpdatePlatform,
    private val installedVersion: String,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow<UpdateState>(UpdateState.None)
    val state: StateFlow<UpdateState> = _state.asStateFlow()
    private var checkJob: Job? = null
    private var dismissed = false

    /** À appeler à l'ouverture de l'appli. Une seule vérification à la fois, une seule par ouverture. */
    fun checkOnOpen() {
        if (checkJob?.isActive == true || _state.value !is UpdateState.None) return
        dismissed = false
        checkJob = scope.launch {
            val latest = runCatching { platform.fetchLatest() }.getOrNull() ?: return@launch
            if (!dismissed && Versions.isNewer(latest.version, installedVersion)) _state.value = UpdateState.Available(latest)
        }
    }

    /** « Plus tard » : la bannière disparaît jusqu'à la prochaine ouverture. */
    fun dismiss() {
        dismissed = true
        _state.value = UpdateState.None
    }

    /** « Mettre à jour » ou « Réessayer » : télécharge l'APK puis lance l'installation. */
    fun update() {
        val release = when (val s = _state.value) {
            is UpdateState.Available -> s.release
            is UpdateState.Failed -> s.release
            is UpdateState.NeedsPermission -> return install(s.release, s.apk)
            is UpdateState.Installing -> return install(s.release, s.apk)
            else -> return
        }
        _state.value = UpdateState.Downloading(release, 0f)
        scope.launch {
            val apk = runCatching {
                platform.download(release) { p -> _state.value = UpdateState.Downloading(release, p.coerceIn(0f, 1f)) }
            }.getOrElse {
                _state.value = UpdateState.Failed(release, "Le téléchargement a échoué. Vérifie ta connexion.")
                return@launch
            }
            install(release, apk)
        }
    }

    /** Au retour dans l'appli : reprend l'installation si l'autorisation vient d'être donnée. */
    fun onResume() {
        val s = _state.value
        if (s is UpdateState.NeedsPermission && platform.canInstall()) install(s.release, s.apk)
    }

    /** Réponse d'Android à l'installation (null = réussie ou en attente). */
    fun onInstallResult(error: String?) {
        val s = _state.value as? UpdateState.Installing ?: return
        _state.value = if (error == null) UpdateState.None else UpdateState.Failed(s.release, error)
    }

    private fun install(release: ReleaseInfo, apk: File) {
        if (!platform.canInstall()) {
            _state.value = UpdateState.NeedsPermission(release, apk)
            platform.openInstallPermission()
            return
        }
        _state.value = UpdateState.Installing(release, apk)
        runCatching { platform.install(apk) }.onFailure {
            _state.value = UpdateState.Failed(release, "L'installation n'a pas pu démarrer.")
        }
    }
}
