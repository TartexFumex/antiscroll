package app.antiscroll.ui

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings as AndroidSettings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.antiscroll.core.UpdateController
import app.antiscroll.core.puzzle.PuzzleKind
import app.antiscroll.core.todayView
import app.antiscroll.data.GithubUpdates
import app.antiscroll.data.Settings
import app.antiscroll.data.SettingsRepository
import app.antiscroll.data.StatsRepository
import app.antiscroll.service.AntiscrollService
import app.antiscroll.service.AppIcon
import app.antiscroll.service.LiveStatus
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

/** L'unique activité. Le téléphone la lance par l'une des deux entrées décrites dans [AppIcon]. */
class AppActivity : ComponentActivity() {
    private val notifPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        val settingsRepo = SettingsRepository(applicationContext)
        val statsRepo = StatsRepository(applicationContext)
        val updates = updateController()
        // Vérification des mises à jour : seulement quand on ouvre l'appli (pas à la rotation).
        if (savedInstanceState == null) updates.checkOnOpen()
        setContent { AntiscrollTheme { Root(settingsRepo, statsRepo, updates, installedVersion()) } }
    }

    override fun onStart() {
        super.onStart()
        LiveStatus.set { it.copy(appVisible = true) }
    }

    override fun onStop() {
        super.onStop()
        LiveStatus.set { it.copy(appVisible = false) }
        AppIcon(applicationContext).onAppHidden()
    }

    private fun installedVersion(): String = packageManager.getPackageInfo(packageName, 0).versionName ?: "?"

    private fun updateController(): UpdateController = GithubUpdates.controller ?: synchronized(GithubUpdates) {
        GithubUpdates.controller ?: UpdateController(
            GithubUpdates(applicationContext, installedVersion()), installedVersion(), MainScope(),
        ).also { GithubUpdates.controller = it }
    }
}

fun isServiceEnabled(context: Context): Boolean {
    val enabled = AndroidSettings.Secure.getString(
        context.contentResolver, AndroidSettings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
    ) ?: return false
    val me = ComponentName(context, AntiscrollService::class.java).flattenToString()
    return enabled.split(':').any { it.equals(me, ignoreCase = true) }
}

/** Temps laissé à Android pour relancer le service avant de le dire arrêté. */
private const val SERVICE_START_MS = 4_000L

@Composable
private fun Root(settingsRepo: SettingsRepository, statsRepo: StatsRepository, updates: UpdateController, installedVersion: String) {
    val ctx = LocalContext.current
    var tab by rememberSaveable { mutableIntStateOf(TAB_HOME) }
    var serviceEnabled by remember { mutableStateOf(true) }
    LifecycleResumeEffect(Unit) { serviceEnabled = isServiceEnabled(ctx); updates.onResume(); onPauseOrDispose {} }
    val updateState by updates.state.collectAsStateWithLifecycle()
    val settings by settingsRepo.settings.collectAsStateWithLifecycle(initialValue = Settings())
    val history by statsRepo.history.collectAsStateWithLifecycle(initialValue = emptyList())
    val live by LiveStatus.live.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    // Activé dans Android mais pas lancé. On attend un peu : au démarrage, Android met un instant à le relier.
    var serviceStopped by remember { mutableStateOf(false) }
    LaunchedEffect(serviceEnabled, live.serviceRunning) {
        serviceStopped = false
        if (serviceEnabled && !live.serviceRunning) {
            delay(SERVICE_START_MS)
            serviceStopped = true
        }
    }
    val update: ((Settings) -> Settings) -> Unit = { t -> scope.launch { settingsRepo.update(t) } }
    val openA11y = { ctx.startActivity(Intent(AndroidSettings.ACTION_ACCESSIBILITY_SETTINGS)) }

    val (todayState, week) = todayView(live.tracker, history, LocalDate.now().toEpochDay())

    val paused = live.tracker.blockedUntilMs?.let { it > System.currentTimeMillis() } == true

    // Partie libre en cours (onglet Jeux) : plein écran, par-dessus les onglets.
    var playing by rememberSaveable { mutableStateOf(false) }
    var playingKind by rememberSaveable { mutableStateOf<PuzzleKind?>(null) }
    if (playing) {
        FreePlayScreen(settings.freePlayDifficulty, playingKind, onExit = { playing = false })
        return
    }

    AntiscrollApp(tab, { tab = it }, banner = { UpdateBanner(updateState, installedVersion, updates::update, updates::dismiss) }) {
        when (tab) {
            TAB_HOME -> HomeScreen(todayState, week, settings, serviceEnabled, serviceStopped, openA11y)
            TAB_APPS -> AppsScreen(settings, serviceEnabled, live.detection, { app, on ->
                update { s -> s.copy(enabledApps = if (on) s.enabledApps + app else s.enabledApps - app) }
            }, openA11y, paused, serviceStopped)
            TAB_GAMES -> GamesScreen(settings.freePlayDifficulty, { d -> update { it.copy(freePlayDifficulty = d) } }) { kind ->
                playingKind = kind; playing = true
            }
            else -> LimitsScreen(settings, paused, update) // TAB_LIMITS
        }
    }
}
