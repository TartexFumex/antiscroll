package app.antiscroll.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.antiscroll.core.puzzle.Difficulty
import app.antiscroll.core.puzzle.Puzzle
import app.antiscroll.core.puzzle.PuzzleFactory
import app.antiscroll.core.puzzle.PuzzleKind
import app.antiscroll.core.puzzle.PuzzleRules

/*
 * Onglet Jeux : les mini-jeux pour le plaisir, sans rapport avec les limites.
 * Son niveau (Settings.freePlayDifficulty) est distinct de celui des modes (Settings.puzzleDifficulty).
 */

/**
 * Règles d'une partie libre : une série au hasard parmi tous les jeux ([kind] null),
 * ou un seul défi du jeu choisi. Le temps est celui du niveau.
 */
fun freePlayRules(
    difficulty: Difficulty,
    kind: PuzzleKind?,
    factory: PuzzleFactory = PuzzleFactory(difficulty = difficulty),
): PuzzleRules {
    val draw: () -> List<Puzzle> =
        if (kind == null) ({ factory.series(kinds = PuzzleKind.ALL) }) else ({ listOf(factory.create(kind)) })
    return PuzzleRules(difficulty, kind?.let { setOf(it) } ?: PuzzleKind.ALL, draw)
}

/** Liste de l'onglet : niveau, série au hasard, puis chaque jeu. [onPlay] reçoit null pour une série. */
@Composable
fun GamesScreen(difficulty: Difficulty, onDifficulty: (Difficulty) -> Unit, onPlay: (PuzzleKind?) -> Unit) {
    val p = LocalPalette.current
    ScreenTitle("Jeux")
    AsCard {
        LabelValueRow("Niveau", difficulty.label)
        ChipRow {
            Difficulty.entries.forEach { d -> Chip(d.label, difficulty == d) { onDifficulty(d) } }
        }
    }
    Button(
        onClick = { onPlay(null) },
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("play-series"),
        shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.buttonColors(containerColor = p.accent),
    ) { Text("Série au hasard", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp) }
    AsCard {
        PuzzleKind.entries.forEach { kind ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onPlay(kind) }
                    .testTag("play-${kind.name}").padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(kind.title, color = p.ink, fontSize = 16.sp, modifier = Modifier.weight(1f))
                Text("›", color = p.muted, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            }
        }
    }
}

/**
 * Partie libre plein écran : réussite → « Bravo ! » (rejouer ou revenir), erreur → nouvelle série.
 * Aucun effet sur les limites, le verrou du mode jeu ni les statistiques.
 */
@Composable
fun FreePlayScreen(
    difficulty: Difficulty,
    kind: PuzzleKind?,
    onExit: () -> Unit,
    clock: () -> Long = System::currentTimeMillis,
    memoryShowMs: Long = difficulty.memoryShowMs,
    rules: () -> PuzzleRules = { freePlayRules(difficulty, kind) },
) {
    BackHandler(onBack = onExit)
    var round by rememberSaveable { mutableIntStateOf(0) }
    var won by rememberSaveable { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().background(BlockColors.background).systemBarsPadding()) {
        if (won) {
            WinScreen(onAgain = { won = false; round++ }, onExit = onExit)
        } else {
            key(round) {
                PuzzleGameScreen(
                    onUnlocked = { won = true },
                    onHome = onExit,
                    rules = remember { rules() },
                    clock = clock,
                    memoryShowMs = memoryShowMs,
                    homeLabel = "Retour aux jeux",
                    header = "Jeux · ${difficulty.label}",
                )
            }
        }
    }
}

@Composable
private fun WinScreen(onAgain: () -> Unit, onExit: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
    ) {
        Text(
            "Bravo !", color = BlockColors.ink, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold, fontFamily = Manrope,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp).testTag("free-win"),
        )
        Button(
            onClick = onAgain,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("free-again"),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(containerColor = BlockColors.button, contentColor = BlockColors.buttonText),
        ) { Text("Rejouer", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, fontFamily = Manrope) }
        OutlinedButton(
            onClick = onExit,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("free-exit"),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, GameColors.line),
        ) { Text("Retour aux jeux", color = BlockColors.ink, fontWeight = FontWeight.Bold, fontSize = 15.sp, fontFamily = Manrope) }
    }
}
