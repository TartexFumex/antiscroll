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
import app.antiscroll.core.formatGain
import app.antiscroll.core.puzzle.Difficulty
import app.antiscroll.core.puzzle.PuzzleKind
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.foundation.clickable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.testTag

/* ---------- Accueil ---------- */

@Composable
fun HomeScreen(
    today: TrackerState,
    week: List<DayStats>,
    settings: Settings,
    serviceEnabled: Boolean,
    serviceStopped: Boolean = false,
    onEnableService: () -> Unit,
) {
    val p = LocalPalette.current
    ScreenTitle("Aujourd'hui")
    if (!serviceEnabled) EnableServiceCard(onEnableService)
    else if (serviceStopped) StoppedServiceCard(onEnableService)

    AsCard {
        // En hardcore, rien n'est regardé : on montre ce qui a été fermé.
        SmallText(if (settings.hardcore) "Mode hardcore" else "Temps de scroll")
        Text(
            if (settings.hardcore) closuresText(today.blocksToday) else formatMinutes(today.todayMs),
            color = p.ink, fontSize = if (settings.hardcore) 34.sp else 44.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 46.sp,
        )
        val cap = settings.dailyCapMinutes
        if (settings.hardcore) {
            if (today.todayMs > 0) SmallText("Temps de scroll aujourd'hui : ${formatMinutes(today.todayMs)}")
        } else if (cap > 0) {
            ProgressBar(today.todayMs.toFloat() / (cap * Limits.MINUTE + today.dailyBonusMs), Modifier.padding(top = 6.dp))
            SmallText(dailyCapText(cap, today.dailyBonusMs))
        } else {
            ProgressBar(today.sessionMs.toFloat() / (settings.sessionMinutes * Limits.MINUTE), Modifier.padding(top = 6.dp))
            SmallText("Session en cours : ${formatMinutes(today.sessionMs)} sur ${settings.sessionMinutes} min")
        }
    }

    val apps = MonitoredApp.entries.filter { (it in settings.enabledApps && !settings.hardcore) || (today.todayByApp[it] ?: 0) > 0 }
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
            SmallText(if (settings.hardcore) closuresText(blocks) else if (blocks == 1) "1 blocage" else "$blocks blocages")
        }
        WeekBars(week, byBlocks = settings.hardcore)
    }
}

/** « 1 fermeture », « 12 fermetures » : ce que le mode hardcore a fermé. */
fun closuresText(n: Int): String = "$n fermeture${if (n > 1) "s" else ""}"

/** Hauteur des barres : temps de scroll, ou nombre de fermetures avec [byBlocks] (mode hardcore). */
@Composable
fun WeekBars(week: List<DayStats>, byBlocks: Boolean = false) {
    val p = LocalPalette.current
    fun value(d: DayStats): Long = if (byBlocks) d.blocks.toLong() else d.totalMs
    val max = (week.maxOfOrNull(::value) ?: 0L).coerceAtLeast(1L)
    val days = listOf("L", "M", "M", "J", "V", "S", "D")
    Row(Modifier.fillMaxWidth().height(110.dp).padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        week.forEach { d ->
            Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                    val f = (value(d).toFloat() / max).coerceIn(0.04f, 1f)
                    Box(
                        Modifier.fillMaxWidth().fillMaxHeight(f)
                            .testTag("week-bar-${d.epochDay}")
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

/** Le service est activé dans les réglages Android, mais il ne tourne pas. */
@Composable
fun StoppedServiceCard(onOpenSettings: () -> Unit) {
    val p = LocalPalette.current
    AsCard(color = p.accentSoft) {
        Text("Antiscroll est arrêté", color = p.ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        SmallText("Le téléphone a coupé le service : rien n'est surveillé. Désactive puis réactive Antiscroll dans les réglages d'accessibilité.")
        SmallText("Pour l'éviter : Réglages › Applis › Antiscroll › Batterie › Sans restriction.", size = 12.sp)
        Button(
            onClick = onOpenSettings, shape = RoundedCornerShape(14.dp),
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
    paused: Boolean = false,
    serviceStopped: Boolean = false,
) {
    val p = LocalPalette.current
    ScreenTitle("Apps surveillées")
    if (paused) PausedCard()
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
    if (serviceEnabled && serviceStopped) {
        StoppedServiceCard(onEnableService)
    } else if (serviceEnabled) {
        AsCard(color = p.accentSoft) {
            Text("Service actif", color = p.ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            SmallText("Accessibilité activée · aucune donnée envoyée")
            SmallText(detectionLabel(detection), color = p.ink)
        }
    } else {
        EnableServiceCard(onEnableService)
    }
}

const val PAUSED_TEXT = "Désactiver une appli, changer de mode ou de plafond prendra effet à la fin de la pause."

/** Prévient que certains réglages attendent la fin de la pause. */
@Composable
private fun PausedCard() {
    AsCard(color = LocalPalette.current.accentSoft) {
        Text("Pause en cours", color = LocalPalette.current.ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        SmallText(PAUSED_TEXT)
    }
}

fun detectionLabel(d: Detection): String = when (d) {
    Detection.Ignored -> "En ce moment : aucune appli surveillée ouverte"
    is Detection.OtherScreen -> "En ce moment : ${d.app.label}, hors ${d.app.feedLabel}"
    is Detection.ShortFeed -> "En ce moment : ${d.app.feedLabel}, le temps compte"
}

/* ---------- Limites ---------- */

const val HARDCORE_ON_TEXT = "Ferme Shorts, Reels et TikTok dès l'ouverture, et le fil d'accueil après trop de scroll."

const val PUZZLE_GAME_TEXT = "Des casse-têtes à réussir pour rouvrir les applis."

/** Ce que change le niveau du mode jeu, affiché sous les puces. */
fun difficultyText(d: Difficulty): String = when (d) {
    Difficulty.EASY -> "3 casse-têtes en 1 min."
    Difficulty.HARD -> "4 casse-têtes plus durs en 1 min."
    Difficulty.EXTREME -> "5 casse-têtes très durs en 45 s."
}

/** Mode classique : ce que rapportent les mini-jeux, sous le choix du niveau. */
const val MINI_GAME_TEXT = "Pendant une pause ou au plafond du jour, réussis un mini-jeu pour gagner un peu de temps."

/** « Plafond du jour : 60 min », plus le temps gagné aux mini-jeux s'il y en a. */
fun dailyCapText(capMinutes: Int, bonusMs: Long): String =
    "Plafond du jour : $capMinutes min" + if (bonusMs > 0) " (+${formatGain(bonusMs)} gagnées)" else ""

/** Nombre de mini-jeux cochés : « Tous » ou « 4 sur 10 ». */
fun puzzleKindsText(kinds: Set<PuzzleKind>): String =
    if (kinds.size >= PuzzleKind.ALL.size) "Tous" else "${kinds.size} sur ${PuzzleKind.ALL.size}"

/** Coche ou décoche un mini-jeu ; le dernier coché reste coché (une série a besoin d'au moins un jeu). */
fun Settings.withPuzzleKind(kind: PuzzleKind, on: Boolean): Settings {
    val kinds = if (on) puzzleKinds + kind else puzzleKinds - kind
    return if (kinds.isEmpty()) this else copy(puzzleKinds = kinds)
}

/** Ligne « Jeux  Tous › » qui ouvre le choix des mini-jeux. */
@Composable
private fun PuzzleKindsRow(settings: Settings, showOnEntry: Boolean, onOpen: () -> Unit) {
    val p = LocalPalette.current
    Row(
        Modifier.bringIntoViewOnEntry(showOnEntry).fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onOpen).testTag("games-row").padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Jeux", color = p.ink, fontSize = 16.sp, modifier = Modifier.weight(1f))
        Text(puzzleKindsText(settings.puzzleKinds), color = p.ink, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
        Text("  ›", color = p.muted, fontWeight = FontWeight.Bold, fontSize = 20.sp)
    }
}

/** Sous-menu des Limites : les mini-jeux présents dans les séries (mode jeu et mini-jeux de pause). */
@Composable
fun PuzzleKindsScreen(settings: Settings, onChange: ((Settings) -> Settings) -> Unit, onBack: () -> Unit) {
    val p = LocalPalette.current
    BackHandler(onBack = onBack)
    Text(
        "‹ Limites", color = p.accent, fontWeight = FontWeight.Bold, fontSize = 16.sp,
        // L'écran des Limites était peut-être défilé : on remonte pour voir le retour et le titre.
        modifier = Modifier.bringIntoViewOnEntry().clip(RoundedCornerShape(12.dp)).clickable(onClick = onBack).testTag("games-back").padding(vertical = 6.dp, horizontal = 2.dp),
    )
    ScreenTitle("Mini-jeux")
    AsCard {
        PuzzleKind.entries.forEach { kind ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(kind.title, color = p.ink, fontSize = 16.sp, modifier = Modifier.weight(1f).padding(end = 10.dp))
                AccentSwitch(kind in settings.puzzleKinds, { on -> onChange { it.withPuzzleKind(kind, on) } }, tag = "game-${kind.name}")
            }
        }
    }
}

/** Fait défiler l'écran jusqu'à cet élément quand il apparaît (si [enabled]). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Modifier.bringIntoViewOnEntry(enabled: Boolean = true): Modifier {
    if (!enabled) return this
    val requester = remember { BringIntoViewRequester() }
    LaunchedEffect(Unit) { requester.bringIntoView() }
    return bringIntoViewRequester(requester)
}

@Composable
fun LimitsScreen(settings: Settings, paused: Boolean = false, onChange: ((Settings) -> Settings) -> Unit) {
    val p = LocalPalette.current
    val timed = !settings.hardcore
    var kindsOpen by rememberSaveable { mutableStateOf(false) }
    // Au retour du sous-menu, on retrouve la ligne « Jeux » à l'écran.
    var backFromKinds by rememberSaveable { mutableStateOf(false) }
    if (kindsOpen) {
        PuzzleKindsScreen(settings, onChange) { kindsOpen = false; backFromKinds = true }
        return
    }
    ScreenTitle("Limites")
    if (paused) PausedCard()
    AsCard(color = if (settings.hardcore) p.accentSoft else p.card) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Mode hardcore", color = p.ink, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, modifier = Modifier.weight(1f))
            AccentSwitch(settings.hardcore, { c -> onChange { it.copy(hardcore = c) } }, tag = "hardcore-toggle")
        }
        SmallText(HARDCORE_ON_TEXT)
        if (settings.hardcore) {
            LabelValueRow("Scroll du fil d'accueil", formatShortDuration(settings.feedScrollSeconds))
            // Les puces passent à la ligne si l'écran est trop étroit.
            ChipRow {
                Settings.FEED_SCROLL_CHOICES.forEach { s ->
                    Chip(formatShortDuration(s), settings.feedScrollSeconds == s) { onChange { it.copy(feedScrollSeconds = s) } }
                }
            }
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Mode jeu", color = p.ink, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                AccentSwitch(settings.puzzleGame, { c -> onChange { it.copy(puzzleGame = c) } }, tag = "puzzle-toggle")
            }
            SmallText(PUZZLE_GAME_TEXT, size = 12.sp)
            if (settings.puzzleGame) {
                LabelValueRow("Niveau du jeu", settings.puzzleDifficulty.label)
                ChipRow {
                    Difficulty.entries.forEach { d ->
                        Chip(d.label, settings.puzzleDifficulty == d) { onChange { it.copy(puzzleDifficulty = d) } }
                    }
                }
                SmallText(difficultyText(settings.puzzleDifficulty), size = 12.sp)
                PuzzleKindsRow(settings, backFromKinds) { kindsOpen = true }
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
    // Mode classique : niveau des mini-jeux de l'écran de blocage (en hardcore, il se règle sous « Mode jeu »).
    if (timed) {
        AsCard {
            Text("Mini-jeux", color = p.ink, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
            SmallText(MINI_GAME_TEXT, size = 12.sp)
            LabelValueRow("Niveau", settings.puzzleDifficulty.label)
            ChipRow {
                Difficulty.entries.forEach { d ->
                    Chip(d.label, settings.puzzleDifficulty == d) { onChange { it.copy(puzzleDifficulty = d) } }
                }
            }
            SmallText(difficultyText(settings.puzzleDifficulty), size = 12.sp)
            PuzzleKindsRow(settings, backFromKinds) { kindsOpen = true }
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
