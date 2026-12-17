package app.antiscroll.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.antiscroll.core.puzzle.CapitalQuiz
import app.antiscroll.core.puzzle.Capitals
import app.antiscroll.core.puzzle.Chronology
import app.antiscroll.core.puzzle.HistoricEvent
import app.antiscroll.core.puzzle.Ink
import app.antiscroll.core.puzzle.StroopButtons
import app.antiscroll.core.puzzle.StroopQuiz
import kotlinx.coroutines.delay

/* ---------- 8. Capitales ---------- */

@Composable
internal fun CapitalsGame(p: CapitalQuiz, onSolved: () -> Unit, onFailed: () -> Unit) {
    var round by remember { mutableIntStateOf(0) }
    val current = p.rounds[round]
    Instruction(if (p.streak > 1) "Quelle est sa capitale ? ${p.streak} à trouver d'affilée." else "Quelle est sa capitale ?")
    GameText("$round / ${p.streak}", color = GameColors.muted, size = 14.sp, modifier = Modifier.testTag("capital-progress"))
    Panel {
        WordSafeText(
            current.country.name, sizes = listOf(26.sp, 22.sp, 19.sp, 16.sp), color = BlockColors.ink,
            modifier = Modifier.fillMaxWidth().testTag("capital-country"),
        )
    }
    TileGrid(current.options, 2) { o, m ->
        NameTile(Capitals.of(o.code), "capital-${o.code}", m) {
            if (!current.check(o)) onFailed()
            else if (round + 1 == p.streak) onSolved()
            else round++
        }
    }
}

/* ---------- 9. Chronologie ---------- */

/** Temps pendant lequel l'année d'un événement mal placé reste visible avant la nouvelle série. */
internal const val CHRONO_MISS_SHOW_MS = 1_500L

/** Bordure d'un événement mal placé. */
private val MissColor = Color(0xFFFF8A80)

@Composable
internal fun ChronologyGame(p: Chronology, onSolved: () -> Unit, onFailed: () -> Unit) {
    var done by remember { mutableIntStateOf(0) }
    /** Événement touché trop tôt : son année s'affiche un instant, puis la série repart. */
    var missed by remember { mutableStateOf<HistoricEvent?>(null) }
    val order = remember(p) { p.order }
    LaunchedEffect(missed) {
        if (missed != null) { delay(CHRONO_MISS_SHOW_MS); onFailed() }
    }
    Instruction("Touche les événements du plus ancien au plus récent.")
    GameText(
        if (missed != null) "Raté : ce n'était pas le plus ancien." else "$done / ${p.count}",
        color = if (missed != null) MissColor else GameColors.muted, size = 14.sp, modifier = Modifier.testTag("chrono-progress"),
    )
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        p.layout.forEach { e ->
            val rank = order.indexOf(e)
            val placed = rank < done
            val miss = missed == e
            Button(
                onClick = {
                    if (missed != null) return@Button
                    if (!p.isCorrectTap(done, e)) missed = e
                    else {
                        done++
                        if (done == p.count) onSolved()
                    }
                },
                enabled = !placed,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("event-${e.year}"),
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                border = BorderStroke(if (miss) 3.dp else 1.dp, if (miss) MissColor else if (placed) BlockColors.ring else GameColors.line),
                colors = ButtonDefaults.buttonColors(
                    containerColor = GameColors.tile,
                    contentColor = BlockColors.ink,
                    disabledContainerColor = BlockColors.ring,
                    disabledContentColor = BlockColors.background,
                ),
            ) {
                // Dès qu'il est touché : son année (et son rang s'il est bien placé), sous le texte.
                Column(Modifier.fillMaxWidth()) {
                    Text(e.label, fontSize = 15.sp, fontWeight = FontWeight.Bold, fontFamily = Manrope, lineHeight = 19.sp)
                    if (placed || miss) {
                        Text(
                            if (placed) "${rank + 1}. ${e.yearText}" else e.yearText,
                            color = if (miss) MissColor else Color.Unspecified,
                            fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, fontFamily = Manrope, maxLines = 1, softWrap = false,
                            modifier = Modifier.testTag("year-${e.year}"),
                        )
                    }
                }
            }
        }
    }
}

/* ---------- 10. Stroop des couleurs ---------- */

private val Ink.color: Color get() = Color(argb)

/** Fond sombre du mot : toutes les encres y restent lisibles, jaune compris. */
private val StroopPanel = Color(0xFF0A2526)

@Composable
internal fun StroopGame(p: StroopQuiz, onSolved: () -> Unit, onFailed: () -> Unit) {
    var round by remember { mutableIntStateOf(0) }
    val current = p.rounds[round]
    Instruction("Touche la couleur de l'encre, pas le mot.")
    GameText("$round / ${p.streak}", color = GameColors.muted, size = 14.sp, modifier = Modifier.testTag("stroop-progress"))
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(StroopPanel)
            .border(1.dp, GameColors.line, RoundedCornerShape(24.dp)).padding(vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            current.word.word, color = current.ink.color, fontSize = 36.sp, fontWeight = FontWeight.ExtraBold,
            fontFamily = Manrope, maxLines = 1, softWrap = false, modifier = Modifier.testTag("stroop-word"),
        )
    }
    // Noms sur deux colonnes : « VIOLET » tient en grande police sur un écran de 320 dp.
    val columns = if (p.buttons == StroopButtons.SWATCHES && p.choices.size > 4) 3 else 2
    TileGrid(p.choices.indices.toList(), columns) { i, m ->
        val choice = p.choices[i]
        val pick: () -> Unit = {
            when {
                !current.check(choice) -> onFailed()
                round + 1 == p.streak -> onSolved()
                else -> round++
            }
        }
        when (p.buttons) {
            StroopButtons.SWATCHES -> Button(
                onClick = pick,
                modifier = m.heightIn(min = 56.dp).testTag("ink-${choice.name}"),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, GameColors.line),
                colors = ButtonDefaults.buttonColors(containerColor = choice.color),
            ) {}
            else -> Button(
                onClick = pick,
                modifier = m.heightIn(min = 56.dp).testTag("ink-${choice.name}"),
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(horizontal = 2.dp),
                border = BorderStroke(1.dp, GameColors.line),
                colors = ButtonDefaults.buttonColors(containerColor = StroopPanel),
            ) {
                Text(
                    choice.word,
                    color = if (p.buttons == StroopButtons.MISLEADING_NAMES) p.labelInks[i].color else BlockColors.ink,
                    fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, fontFamily = Manrope, maxLines = 1, softWrap = false,
                )
            }
        }
    }
}
