package app.antiscroll.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.antiscroll.core.DayStats
import app.antiscroll.core.Detection
import app.antiscroll.core.Limits
import app.antiscroll.core.MonitoredApp
import app.antiscroll.core.TrackerState
import app.antiscroll.core.formatMinutes
import app.antiscroll.core.formatShortDuration
import app.antiscroll.data.Settings
import app.antiscroll.core.puzzle.Difficulty

/* ---------- Accueil ---------- */

@Composable
fun HomeScreen(
    today: TrackerState,
    week: List<DayStats>,
    settings: Settings,
    serviceEnabled: Boolean,
    onEnableService: () -> Unit,
) {
    val p = LocalPalette.current
    ScreenTitle("Aujourd'hui")
    if (!serviceEnabled) EnableServiceCard(onEnableService)

    AsCard {
        SmallText("Temps de scroll")
        Text(formatMinutes(today.todayMs), color = p.ink, fontSize = 44.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 46.sp)
        val cap = settings.dailyCapMinutes
        if (settings.hardcore) {
            SmallText("Mode hardcore : ${today.blocksToday} fermeture${if (today.blocksToday > 1) "s" else ""} aujourd'hui")
        } else if (cap > 0) {
            ProgressBar(today.todayMs.toFloat() / (cap * Limits.MINUTE), Modifier.padding(top = 6.dp))
            SmallText("Plafond du jour : $cap min")
        } else {
            ProgressBar(today.sessionMs.toFloat() / (settings.sessionMinutes * Limits.MINUTE), Modifier.padding(top = 6.dp))
            SmallText("Session en cours : ${formatMinutes(today.sessionMs)} sur ${settings.sessionMinutes} min")
        }
    }

    val apps = MonitoredApp.entries.filter { it in settings.enabledApps || (today.todayByApp[it] ?: 0) > 0 }
    if (apps.isNotEmpty()) {
        AsCard {
            apps.forEachIndexed { i, app ->
                if (i > 0) Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(app, 36.dp)
                    Text(app.feedLabel, color = p.ink, fontSize = 16.sp, modifier = Modifier.weight(1f).padding(start = 12.dp))
                    Text(formatMinutes(today.todayByApp[app] ?: 0), color = p.ink, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                }
            }
        }
    }

    AsCard {
        val blocks = week.sumOf { it.blocks }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Cette semaine", color = p.ink, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.weight(1f))
            SmallText(if (blocks == 1) "1 blocage" else "$blocks blocages")
        }
        WeekBars(week)
    }
}

@Composable
fun WeekBars(week: List<DayStats>) {
    val p = LocalPalette.current
    val max = (week.maxOfOrNull { it.totalMs } ?: 0L).coerceAtLeast(1L)
    val days = listOf("L", "M", "M", "J", "V", "S", "D")
    Row(Modifier.fillMaxWidth().height(110.dp).padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        week.forEach { d ->
            Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                    val f = (d.totalMs.toFloat() / max).coerceIn(0.04f, 1f)
                    Box(
                        Modifier.fillMaxWidth().fillMaxHeight(f)
                            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 3.dp, bottomEnd = 3.dp))
                            .background(if (d.blocks > 0) p.accent else p.track),
                    )
                }
                val dow = java.time.LocalDate.ofEpochDay(d.epochDay).dayOfWeek.value - 1
                SmallText(days[dow], size = 11.sp)
            }
        }
    }
}

@Composable
fun EnableServiceCard(onEnableService: () -> Unit) {
    val p = LocalPalette.current
    AsCard(color = p.accentSoft) {
        Text("Active le service Antiscroll", color = p.ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        SmallText("Il lit seulement le nom de l'appli ouverte et les identifiants techniques des écrans, jamais leur contenu. Rien ne quitte le téléphone.")
        SmallText("Si Android affiche « paramètre restreint » : Réglages › Applis › Antiscroll › ⋮ › Autoriser les paramètres restreints.", size = 12.sp)
        Button(
            onClick = onEnableService, shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = Color.White),
            modifier = Modifier.padding(top = 4.dp),
        ) { Text("Ouvrir les réglages d'accessibilité", fontWeight = FontWeight.Bold) }
    }
}

/* ---------- Apps ---------- */

@Composable
fun AppsScreen(
    settings: Settings,
    serviceEnabled: Boolean,
    detection: Detection,
    onToggle: (MonitoredApp, Boolean) -> Unit,
    onEnableService: () -> Unit,
) {
    val p = LocalPalette.current
    ScreenTitle("Apps surveillées")
    MonitoredApp.entries.forEach { app ->
        AsCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIcon(app)
                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                    Text(app.label, color = p.ink, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                    SmallText(app.scopeLabel)
                }
                AccentSwitch(app in settings.enabledApps, { onToggle(app, it) }, tag = "toggle-${app.name}")
            }
        }
    }
    if (serviceEnabled) {
        AsCard(color = p.accentSoft) {
            Text("Service actif", color = p.ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            SmallText("Accessibilité activée · aucune donnée envoyée")
            SmallText(detectionLabel(detection), color = p.ink)
        }
    } else {
        EnableServiceCard(onEnableService)
    }
}

fun detectionLabel(d: Detection): String = when (d) {
    Detection.Ignored -> "En ce moment : aucune appli surveillée ouverte"
    is Detection.OtherScreen -> "En ce moment : ${d.app.label}, hors ${d.app.feedLabel}"
    is Detection.ShortFeed -> "En ce moment : ${d.app.feedLabel}, le temps compte"
}

/* ---------- Limites ---------- */

const val HARDCORE_ON_TEXT = "Shorts, Reels et TikTok se ferment dès l'ouverture, et le fil d'accueil après trop de scroll. Les limites de temps ci-dessous ne servent plus."

const val PUZZLE_GAME_TEXT = "Après une fermeture, toutes les applis surveillées restent verrouillées : pour en rouvrir une, réussis une série de casse-têtes tirés au hasard, en temps limité."

/** Ce que change le niveau du mode jeu, affiché sous les puces. */
fun difficultyText(d: Difficulty): String = when (d) {
    Difficulty.EASY -> "3 casse-têtes en 1 min."
    Difficulty.HARD -> "4 casse-têtes en 1 min : calculs à 3 chiffres, suites à taper, mémoire 4×4, nombres de 1 à 20, mots de 8 lettres."
    Difficulty.EXTREME -> "5 casse-têtes en 45 s : deux opérations, suites à taper, mémoire 5×5 très rapide, 1-A-2-B…, mots de 9 à 10 lettres."
}

@Composable
fun LimitsScreen(settings: Settings, onChange: ((Settings) -> Settings) -> Unit) {
    val p = LocalPalette.current
    val timed = !settings.hardcore
    ScreenTitle("Limites")
    AsCard(color = if (settings.hardcore) p.accentSoft else p.card) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Mode hardcore", color = p.ink, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, modifier = Modifier.weight(1f))
            AccentSwitch(settings.hardcore, { c -> onChange { it.copy(hardcore = c) } }, tag = "hardcore-toggle")
        }
        SmallText(
            if (settings.hardcore) HARDCORE_ON_TEXT
            else "Ferme Shorts, Reels et TikTok dès leur ouverture, sans compte à rebours.",
        )
        if (settings.hardcore) {
            LabelValueRow("Scroll du fil d'accueil", formatShortDuration(settings.feedScrollSeconds))
            // Cinq choix : la rangée défile si l'écran est trop étroit.
            Row(
                Modifier.padding(top = 2.dp).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Settings.FEED_SCROLL_CHOICES.forEach { s ->
                    Chip(formatShortDuration(s), settings.feedScrollSeconds == s) { onChange { it.copy(feedScrollSeconds = s) } }
                }
            }
            SmallText("Par ouverture de l'appli. Stories, messages et vidéos regardées ne comptent pas.", size = 12.sp)
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Mode jeu", color = p.ink, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                AccentSwitch(settings.puzzleGame, { c -> onChange { it.copy(puzzleGame = c) } }, tag = "puzzle-toggle")
            }
            SmallText(PUZZLE_GAME_TEXT, size = 12.sp)
            if (settings.puzzleGame) {
                LabelValueRow("Niveau du jeu", settings.puzzleDifficulty.label)
                Row(Modifier.padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Difficulty.entries.forEach { d ->
                        Chip(d.label, settings.puzzleDifficulty == d) { onChange { it.copy(puzzleDifficulty = d) } }
                    }
                }
                SmallText(difficultyText(settings.puzzleDifficulty), size = 12.sp)
            }
        }
    }
    AsCard(dimmed = !timed) {
        LabelValueRow("Session max", "${settings.sessionMinutes} min")
        AccentSlider(settings.sessionMinutes.toFloat(), 5f..60f, steps = 10, tag = "session-slider", enabled = timed) { v ->
            onChange { it.copy(sessionMinutes = v.toInt()) }
        }
    }
    AsCard(dimmed = !timed) {
        LabelValueRow("Durée du blocage", "${settings.cooldownMinutes} min")
        Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Settings.COOLDOWN_CHOICES.forEach { m ->
                Chip("$m", settings.cooldownMinutes == m, enabled = timed) { onChange { it.copy(cooldownMinutes = m) } }
            }
        }
    }
    AsCard(dimmed = !timed) {
        LabelValueRow("Plafond quotidien", if (settings.dailyCapMinutes == 0) "aucun" else "${settings.dailyCapMinutes} min")
        AccentSlider(settings.dailyCapMinutes.toFloat(), 0f..180f, steps = 11, tag = "daily-slider", enabled = timed) { v ->
            onChange { it.copy(dailyCapMinutes = v.toInt()) }
        }
    }
    AsCard(dimmed = !timed) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Alerte à 80 %", color = p.ink, fontSize = 16.sp, modifier = Modifier.weight(1f))
            AccentSwitch(settings.warnEnabled, { c -> onChange { it.copy(warnEnabled = c) } }, tag = "warn-toggle", enabled = timed)
        }
    }
}

/* ---------- Coquille ---------- */

@Composable
fun AntiscrollApp(
    tab: Int,
    onTab: (Int) -> Unit,
    banner: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxSize().background(p.background).systemBarsPadding()) {
        Column(
            Modifier.weight(1f).fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            banner()
            content()
        }
        BottomTabs(tab, onTab)
    }
}
