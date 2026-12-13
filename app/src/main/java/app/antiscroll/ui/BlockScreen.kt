package app.antiscroll.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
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

/** Écran de blocage du design Calme. [clock] est injectable pour les tests. */
@Composable
fun BlockScreen(
    untilMs: Long,
    reason: BlockReason,
    app: MonitoredApp,
    todayMs: Long,
    onHome: () -> Unit,
    clock: () -> Long = System::currentTimeMillis,
) {
    var now by remember { mutableLongStateOf(clock()) }
    val total = remember(untilMs) { (untilMs - clock()).coerceAtLeast(1) }
    LaunchedEffect(untilMs) {
        while (now < untilMs) { delay(250); now = clock() }
    }
    val left = (untilMs - now).coerceAtLeast(0)
    Column(
        Modifier.fillMaxSize()
            .background(BlockColors.background)
            .padding(horizontal = 28.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Antiscroll", color = BlockColors.ink.copy(alpha = .7f), fontWeight = FontWeight.Bold, fontSize = 14.sp, fontFamily = Manrope)
            Text(blockTitle(reason), color = BlockColors.ink, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold, fontFamily = Manrope, textAlign = TextAlign.Center)
            Text(blockSubtitle(todayMs, app), color = BlockColors.ink.copy(alpha = .85f), fontSize = 16.sp, fontFamily = Manrope, textAlign = TextAlign.Center)
        }
        Box(Modifier.size(240.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val w = 14.dp.toPx()
                drawArc(BlockColors.track, 0f, 360f, false, style = Stroke(w))
                drawArc(BlockColors.ring, -90f, 360f * left / total, false, style = Stroke(w, cap = StrokeCap.Round))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(formatCountdown(left), color = BlockColors.ink, fontSize = 52.sp, fontWeight = FontWeight.ExtraBold, fontFamily = Manrope)
                if (left > 0) Text("inspire… expire…", color = BlockColors.ink.copy(alpha = .75f), fontSize = 13.sp, fontFamily = Manrope)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(
                if (left > 0) "${app.label} reste verrouillé jusqu'à la fin du compte à rebours."
                else "Pause terminée. Tu peux reprendre, ou faire autre chose.",
                color = BlockColors.ink.copy(alpha = .8f), textAlign = TextAlign.Center, fontSize = 14.sp, fontFamily = Manrope,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = onHome,
                modifier = Modifier.fillMaxWidth().height(58.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BlockColors.button, contentColor = BlockColors.buttonText),
            ) { Text("Retour à l'accueil", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, fontFamily = Manrope) }
        }
    }
}
