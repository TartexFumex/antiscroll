package app.antiscroll.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.antiscroll.core.formatReaction
import app.antiscroll.core.puzzle.GreenLight
import app.antiscroll.core.puzzle.Light
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

/* ---------- 11. Feu vert ---------- */

/** Temps pour lire la consigne avant la première attente. */
const val LIGHT_LEAD_MS = 600L

/** Le temps moyen reste affiché un instant avant le défi suivant. */
const val LIGHT_RESULT_MS = 700L

/** Au début de chaque attente, appuis ignorés : un double appui involontaire n'est pas « trop tôt ». */
const val LIGHT_IGNORE_MS = 250L

private val LightOff = Color(0xFF6B7878)
private val OnLight = Color(0xFF0A2526)

/** [clock] mesure le temps de réaction affiché. */
@Composable
internal fun GreenLightGame(p: GreenLight, onSolved: () -> Unit, onFailed: (String) -> Unit, clock: () -> Long) {
    /** Couleur allumée, null = gris. Après une erreur, elle reste affichée avec la correction. */
    var shown by remember { mutableStateOf<Light?>(null) }
    val reactions = remember { mutableStateListOf<Long>() }
    /** Heure de chaque appui sur le rond. */
    val taps = remember { Channel<Long>(Channel.UNLIMITED) }

    LaunchedEffect(p) {
        delay(LIGHT_LEAD_MS)
        for (signal in p.signals) {
            shown = null
            delay(LIGHT_IGNORE_MS)
            while (taps.tryReceive().isSuccess) Unit
            if (withTimeoutOrNull(signal.delayMs - LIGHT_IGNORE_MS) { taps.receive() } != null) {
                onFailed("Trop tôt : attends le vert.")
                return@LaunchedEffect
            }
            shown = signal.light
            // Le chrono part à l'image où la couleur apparaît.
            withFrameNanos { }
            val litAt = clock()
            val tappedAt = withTimeoutOrNull(p.windowMs) { taps.receive() }
            when {
                signal.light != Light.GREEN -> if (tappedAt != null) {
                    onFailed("${signal.light.label} : il ne fallait pas toucher.")
                    return@LaunchedEffect
                }
                tappedAt == null -> {
                    onFailed("Trop tard : il fallait toucher en moins de ${formatReaction(p.windowMs)}.")
                    return@LaunchedEffect
                }
                else -> reactions += tappedAt - litAt
            }
        }
        shown = null
        delay(LIGHT_RESULT_MS)
        onSolved()
    }

    val traps = p.traps.joinToString(" ni ") { it.label.lowercase() }
    Instruction("Touche le rond dès qu'il est vert" + if (traps.isEmpty()) "." else ", pas $traps.")
    GameText("${reactions.size} / ${p.greens}", color = GameColors.muted, size = 14.sp, modifier = Modifier.testTag("light-progress"))
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val light = shown
        // Petit écran : rond plus petit, pour rester entier sans défiler même avec une grande police.
        val diameter = if (LocalConfiguration.current.screenHeightDp < 700) 150.dp else 240.dp
        Box(
            Modifier.size(diameter).clip(CircleShape).background(light?.let { Color(it.argb) } ?: LightOff)
                .border(4.dp, GameColors.line, CircleShape)
                .testTag("light")
                .semantics {
                    contentDescription = "Rond ${light?.label?.lowercase() ?: "gris"}"
                    onClick { taps.trySend(clock()).isSuccess }
                }
                // Dès que le doigt se pose, sans attendre qu'il se lève : c'est un jeu de réflexe.
                .pointerInput(p) {
                    awaitEachGesture {
                        awaitFirstDown()
                        taps.trySend(clock())
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            if (light != null) {
                GameText(light.symbol, color = OnLight, size = 72.sp, weight = FontWeight.ExtraBold)
            } else if (reactions.isNotEmpty()) {
                // Entre deux couleurs : le dernier temps de réaction ; à la fin, la moyenne.
                val done = reactions.size == p.greens
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    GameText(if (done) "En moyenne" else "Réaction", size = 14.sp, weight = FontWeight.Bold)
                    GameText(
                        formatReaction(if (done) reactions.average().toLong() else reactions.last()),
                        size = 30.sp, weight = FontWeight.ExtraBold, modifier = Modifier.testTag("light-reaction"),
                    )
                }
            }
        }
    }
}
