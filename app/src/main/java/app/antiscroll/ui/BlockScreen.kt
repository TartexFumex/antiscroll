package app.antiscroll.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.platform.testTag
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.antiscroll.core.BlockReason
import app.antiscroll.core.MonitoredApp
import app.antiscroll.core.blockSubtitle
import app.antiscroll.core.formatCountdown
import kotlinx.coroutines.delay

fun blockTitle(reason: BlockReason) = when (reason) {
    BlockReason.DAILY_CAP -> "Plafond du jour atteint."
    BlockReason.COOLDOWN -> "Toujours en pause."
    BlockReason.SESSION_LIMIT -> "Respire."
}

fun capText(app: MonitoredApp): String =
    if (app.messagesInPause) "C'est fini pour aujourd'hui. Tes messages et ton profil restent ouverts."
    else if (app.feedLabel == app.label) "C'est fini pour aujourd'hui. Rendez-vous demain."
    else "C'est fini pour aujourd'hui. Le reste de l'appli ${app.label} reste ouvert."

/**
 * Écran de blocage du design Calme. [clock] est injectable pour les tests.
 *
 * Mode classique : si [miniGameText] est donné, un bouton « Mini-jeu » ([onMiniGame]) permet de
 * gagner du temps (pause raccourcie ou plafond du jour rallongé). [notice] annonce le dernier gain.
 * [totalMs] est la durée complète de la pause, pour que l'anneau reste juste après un gain.
 */
@Composable
fun BlockScreen(
    untilMs: Long,
    reason: BlockReason,
    app: MonitoredApp,
    todayMs: Long,
    onHome: () -> Unit,
    clock: () -> Long = System::currentTimeMillis,
    totalMs: Long? = null,
    miniGameText: String? = null,
    onMiniGame: () -> Unit = {},
    notice: String? = null,
) {
    var now by remember { mutableLongStateOf(clock()) }
    val start = remember(untilMs) { clock() }
    val total = remember(untilMs, totalMs) { maxOf(totalMs ?: 0L, untilMs - start, 1L) }
    LaunchedEffect(untilMs) {
        while (now < untilMs) { delay(250); now = clock() }
    }
    val left = (untilMs - now).coerceAtLeast(0)
    // Plafond du jour : pas de compte à rebours, le flux ne revient qu'à minuit.
    val tomorrow = reason == BlockReason.DAILY_CAP && left > 0
    // Défile sur les petits écrans ou avec une grande police : aucun bouton n'est coupé.
    BoxWithConstraints(Modifier.fillMaxSize().background(BlockColors.background)) {
        val ring = if (maxHeight < 680.dp) 190.dp else 240.dp
        Column(
            Modifier.fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .padding(horizontal = 28.dp, vertical = if (maxHeight < 680.dp) 28.dp else 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Antiscroll", color = BlockColors.ink.copy(alpha = .7f), fontWeight = FontWeight.Bold, fontSize = 14.sp, fontFamily = Manrope)
                Text(blockTitle(reason), color = BlockColors.ink, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold, fontFamily = Manrope, textAlign = TextAlign.Center, lineHeight = 38.sp)
                Text(blockSubtitle(todayMs, app), color = BlockColors.ink.copy(alpha = .85f), fontSize = 16.sp, fontFamily = Manrope, textAlign = TextAlign.Center)
                notice?.let {
                    Text(it, color = BlockColors.ring, fontSize = 15.sp, fontWeight = FontWeight.Bold, fontFamily = Manrope, textAlign = TextAlign.Center, modifier = Modifier.testTag("block-notice"))
                }
            }
            Box(Modifier.padding(vertical = 16.dp).size(ring), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val w = 14.dp.toPx()
                    drawArc(BlockColors.track, 0f, 360f, false, style = Stroke(w))
                    drawArc(BlockColors.ring, -90f, if (tomorrow) 360f else 360f * left / total, false, style = Stroke(w, cap = StrokeCap.Round))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (tomorrow) "Demain" else formatCountdown(left), color = BlockColors.ink, fontSize = if (tomorrow) 40.sp else 52.sp, fontWeight = FontWeight.ExtraBold, fontFamily = Manrope, modifier = Modifier.testTag("block-countdown"))
                    if (left > 0) Text("inspire… expire…", color = BlockColors.ink.copy(alpha = .75f), fontSize = 13.sp, fontFamily = Manrope)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    if (tomorrow) capText(app)
                    else if (left > 0 && app.messagesInPause) "${app.label} reste verrouillé jusqu'à la fin du compte à rebours, sauf tes messages et ton profil."
                    else if (left > 0) "${app.label} reste verrouillé jusqu'à la fin du compte à rebours."
                    else "Pause terminée. Tu peux reprendre, ou faire autre chose.",
                    color = BlockColors.ink.copy(alpha = .8f), textAlign = TextAlign.Center, fontSize = 14.sp, fontFamily = Manrope,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (miniGameText != null && left > 0) {
                    Text(
                        miniGameText, color = BlockColors.ink, textAlign = TextAlign.Center, fontSize = 14.sp,
                        fontWeight = FontWeight.Bold, fontFamily = Manrope, modifier = Modifier.fillMaxWidth().testTag("minigame-offer"),
                    )
                    OutlinedButton(
                        onClick = onMiniGame,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp).testTag("minigame-button"),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(2.dp, BlockColors.ring),
                    ) { Text("Mini-jeu", color = BlockColors.ink, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, fontFamily = Manrope) }
                }
                Button(
                    onClick = onHome,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BlockColors.button, contentColor = BlockColors.buttonText),
                ) { Text("Retour à l'accueil", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, fontFamily = Manrope) }
            }
        }
    }
}
