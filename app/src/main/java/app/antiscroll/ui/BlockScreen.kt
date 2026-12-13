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
import androidx.compose.ui.graphics.Brush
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
    BlockReason.SESSION_LIMIT -> "Pause."
}

/** Écran de blocage, comme la maquette du brief. [clock] est injectable pour les tests. */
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
            .background(Brush.radialGradient(listOf(Color(0xFF2B1110), Color(0xFF0C0D10)), radius = 1800f))
            .padding(horizontal = 28.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(22.dp, Alignment.CenterVertically),
    ) {
        Text("Antiscroll", color = Color.White.copy(alpha = .7f), fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
        Text(
            blockTitle(reason) + "\n" + blockSubtitle(todayMs, app),
            color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center, lineHeight = 32.sp,
        )
        Box(Modifier.size(230.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val w = 16.dp.toPx()
                drawArc(Color(0xFF2C2F36), 0f, 360f, false, style = Stroke(w))
                drawArc(Red, -90f, 360f * left / total, false, style = Stroke(w, cap = StrokeCap.Round))
            }
            Text(formatCountdown(left), color = Color.White, fontSize = 52.sp, fontWeight = FontWeight.ExtraBold)
        }
        Text(
            if (left > 0) "${app.label} reste verrouillé jusqu'à la fin du compte à rebours."
            else "Pause terminée. Tu peux reprendre, ou faire autre chose.",
            color = Color.White.copy(alpha = .8f), textAlign = TextAlign.Center, fontSize = 15.sp,
        )
        Button(
            onClick = onHome,
            modifier = Modifier.fillMaxWidth().height(58.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF111111)),
        ) { Text("Retour à l'accueil", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp) }
    }
}
