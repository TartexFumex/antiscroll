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
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.antiscroll.core.Detection
import app.antiscroll.core.MonitoredApp
import app.antiscroll.core.formatMinutes
import app.antiscroll.data.Settings
import app.antiscroll.data.SettingsRepository
import app.antiscroll.service.AntiscrollService
import app.antiscroll.service.LiveStatus
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val notifPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        val repo = SettingsRepository(applicationContext)
        setContent { AntiscrollTheme { App(repo) } }
    }
}

fun isServiceEnabled(context: Context): Boolean {
    val enabled = AndroidSettings.Secure.getString(
        context.contentResolver, AndroidSettings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
    ) ?: return false
    val me = ComponentName(context, AntiscrollService::class.java).flattenToString()
    return enabled.split(':').any { it.equals(me, ignoreCase = true) }
}

@Composable
private fun App(repo: SettingsRepository) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val settings by repo.settings.collectAsStateWithLifecycle(initialValue = Settings())
    val scope = rememberCoroutineScope()
    val save: ((Settings) -> Settings) -> Unit = { t -> scope.launch { repo.update(t) } }
    Scaffold(bottomBar = {
        NavigationBar {
            listOf("Accueil", "Apps", "Limites").forEachIndexed { i, label ->
                NavigationBarItem(selected = tab == i, onClick = { tab = i }, icon = {}, label = { Text(label) })
            }
        }
    }) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (tab) {
                0 -> HomeTab(settings)
                1 -> AppsTab(settings, save)
                else -> LimitsTab(settings, save)
            }
        }
    }
}

@Composable
private fun Title(text: String) = Text(text, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)

@Composable
private fun HomeTab(settings: Settings) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var enabled by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) { enabled = if (isServiceEnabled(ctx)) 1 else 0; onPauseOrDispose {} }
    val live by LiveStatus.live.collectAsStateWithLifecycle()
    Title("Aujourd'hui")
    if (enabled == 0) {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Active le service Antiscroll", fontWeight = FontWeight.Bold)
                Text("Il lit seulement le nom de l'appli ouverte et les identifiants techniques des écrans, jamais leur contenu. Rien ne quitte le téléphone.")
                Text("Si Android affiche « paramètre restreint » : Réglages › Applis › Antiscroll › ⋮ › Autoriser les paramètres restreints.", fontSize = 13.sp)
                Button(onClick = { ctx.startActivity(Intent(AndroidSettings.ACTION_ACCESSIBILITY_SETTINGS)) }) {
                    Text("Ouvrir les réglages d'accessibilité")
                }
            }
        }
    }
    val t = live.tracker
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Temps de scroll", fontSize = 13.sp)
            Text(formatMinutes(t.todayMs), fontSize = 34.sp, fontWeight = FontWeight.ExtraBold)
            val cap = settings.dailyCapMinutes
            if (cap > 0) {
                LinearProgressIndicator(progress = { (t.todayMs / 60_000f / cap).coerceIn(0f, 1f) }, Modifier.fillMaxWidth())
                Text("Plafond du jour : $cap min", fontSize = 13.sp)
            }
            Text("Session en cours : ${formatMinutes(t.sessionMs)} sur ${settings.sessionMinutes} min")
            Text("${t.swipesToday} vidéos passées · ${t.blocksToday} blocage(s)")
        }
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Détection en direct (prototype)", fontWeight = FontWeight.Bold)
            Text("Service : " + if (live.serviceRunning) "actif" else "arrêté")
            Text("État : " + when (val d = live.detection) {
                Detection.Ignored -> "hors appli surveillée"
                is Detection.OtherScreen -> "${d.app.label}, hors flux de vidéos courtes"
                is Detection.ShortFeed -> "${d.app.label}, flux de vidéos courtes : le temps compte"
            })
            if (live.lastViewIds.isNotEmpty()) {
                Text("Identifiants vus : " + live.lastViewIds.joinToString(", ") { it.substringAfter(":id/") }, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun AppsTab(settings: Settings, save: ((Settings) -> Settings) -> Unit) {
    Title("Apps surveillées")
    MonitoredApp.entries.forEach { app ->
        val on = app in settings.enabledApps
        Card(Modifier.fillMaxWidth()) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(app.label, fontWeight = FontWeight.Bold)
                    Text(
                        when (app) {
                            MonitoredApp.YOUTUBE -> "Shorts uniquement"
                            MonitoredApp.INSTAGRAM -> "Reels uniquement"
                            MonitoredApp.TIKTOK -> "Tout le fil"
                        }, fontSize = 13.sp,
                    )
                }
                Switch(checked = on, onCheckedChange = { c ->
                    save { s -> s.copy(enabledApps = if (c) s.enabledApps + app else s.enabledApps - app) }
                })
            }
        }
    }
}

@Composable
private fun LimitsTab(settings: Settings, save: ((Settings) -> Settings) -> Unit) {
    Title("Limites")
    LimitCard("Session max", "${settings.sessionMinutes} min") {
        Slider(value = settings.sessionMinutes.toFloat(), valueRange = 5f..60f, steps = 10,
            onValueChange = { v -> save { it.copy(sessionMinutes = v.toInt()) } })
    }
    LimitCard("Durée du blocage", "${settings.cooldownMinutes} min") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Settings.COOLDOWN_CHOICES.forEach { m ->
                FilterChip(selected = settings.cooldownMinutes == m, onClick = { save { it.copy(cooldownMinutes = m) } },
                    label = { Text("$m") })
            }
        }
    }
    LimitCard("Plafond quotidien", if (settings.dailyCapMinutes == 0) "aucun" else "${settings.dailyCapMinutes} min") {
        Slider(value = settings.dailyCapMinutes.toFloat(), valueRange = 0f..180f, steps = 11,
            onValueChange = { v -> save { it.copy(dailyCapMinutes = v.toInt()) } })
    }
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Alerte à 80 %", Modifier.weight(1f))
            Switch(checked = settings.warnEnabled, onCheckedChange = { c -> save { it.copy(warnEnabled = c) } })
        }
    }
}

@Composable
private fun LimitCard(label: String, value: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row { Text(label, Modifier.weight(1f)); Text(value, fontWeight = FontWeight.Bold) }
            content()
        }
    }
}
