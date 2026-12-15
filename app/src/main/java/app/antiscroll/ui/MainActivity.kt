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
import app.antiscroll.core.lastSevenDays
import app.antiscroll.data.GithubUpdates
import app.antiscroll.data.Settings
import app.antiscroll.data.SettingsRepository
import app.antiscroll.data.StatsRepository
import app.antiscroll.service.AntiscrollService
import app.antiscroll.service.LiveStatus
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import java.time.LocalDate

class MainActivity : ComponentActivity() {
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

@androidx.compose.runtime.Composable
private fun Root(settingsRepo: SettingsRepository, statsRepo: StatsRepository, updates: UpdateController, installedVersion: String) {
    val ctx = LocalContext.current
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var serviceEnabled by remember { mutableStateOf(true) }
    LifecycleResumeEffect(Unit) { serviceEnabled = isServiceEnabled(ctx); updates.onResume(); onPauseOrDispose {} }
    val updateState by updates.state.collectAsStateWithLifecycle()
    val settings by settingsRepo.settings.collectAsStateWithLifecycle(initialValue = Settings())
    val history by statsRepo.history.collectAsStateWithLifecycle(initialValue = emptyList())
    val live by LiveStatus.live.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val update: ((Settings) -> Settings) -> Unit = { t -> scope.launch { settingsRepo.update(t) } }
    val openA11y = { ctx.startActivity(Intent(AndroidSettings.ACTION_ACCESSIBILITY_SETTINGS)) }

    // Aujourd'hui : la valeur en direct du service prime sur la dernière sauvegarde.
    val today = LocalDate.now().toEpochDay()
    val todayLive = live.tracker.toDayStats()?.takeIf { it.epochDay == today }
    val week = lastSevenDays(history.filter { it.epochDay != today } + listOfNotNull(todayLive ?: history.find { it.epochDay == today }), today)
    val todayState = if (todayLive != null) live.tracker else {
        val saved = history.find { it.epochDay == today }
        live.tracker.copy(todayMs = saved?.totalMs ?: 0, todayByApp = saved?.byApp.orEmpty(), blocksToday = saved?.blocks ?: 0)
    }

    AntiscrollApp(tab, { tab = it }, banner = { UpdateBanner(updateState, installedVersion, updates::update, updates::dismiss) }) {
        when (tab) {
            0 -> HomeScreen(todayState, week, settings, serviceEnabled, openA11y)
            1 -> AppsScreen(settings, serviceEnabled, live.detection, { app, on ->
                update { s -> s.copy(enabledApps = if (on) s.enabledApps + app else s.enabledApps - app) }
            }, openA11y)
            else -> LimitsScreen(settings, live.feedUsedMs, update)
        }
    }
}
