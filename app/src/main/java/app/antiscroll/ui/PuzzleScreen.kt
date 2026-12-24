package app.antiscroll.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.antiscroll.core.formatCountdown
import app.antiscroll.core.puzzle.Anagram
import app.antiscroll.core.puzzle.Arithmetic
import app.antiscroll.core.puzzle.CapitalQuiz
import app.antiscroll.core.puzzle.Chronology
import app.antiscroll.core.puzzle.StroopQuiz
import app.antiscroll.core.puzzle.Difficulty
import app.antiscroll.core.puzzle.FlagMatch
import app.antiscroll.core.puzzle.GreenLight
import app.antiscroll.core.puzzle.MemoryGrid
import app.antiscroll.core.puzzle.NumberOrder
import app.antiscroll.core.puzzle.NumberSequence
import app.antiscroll.core.puzzle.PuzzleRules
import app.antiscroll.core.puzzle.SeriesStep
import app.antiscroll.core.puzzle.WorldMapQuiz
import kotlinx.coroutines.delay

/** Couleurs des tuiles du jeu, sur le fond bleu canard de l'écran de blocage. */
internal object GameColors {
    val tile = Color(0xFF1A4A4B)
    val line = Color(0xFF2C5B5B)
    val muted = Color(0xFFC9D3CF)
}

/** Après une erreur, temps d'affichage de la bonne réponse avant la nouvelle série. */
const val MISS_SHOW_MS = 2_000L

/** Texte et contour de ce qui est raté. */
internal val MissColor = Color(0xFFFF8A80)

/** Durée d'affichage des cases à retenir en Facile (Mémoire de cases). */
val MEMORY_SHOW_MS = Difficulty.EASY.memoryShowMs

/**
 * Mode jeu : série de casse-têtes à finir dans le temps imparti pour rouvrir les applis.
 * Une erreur ou le temps écoulé tire une nouvelle série. [clock] et [rules] sont injectables pour les tests.
 */
@Composable
fun PuzzleGameScreen(
    onUnlocked: () -> Unit,
    onHome: () -> Unit,
    rules: PuzzleRules = remember { PuzzleRules() },
    clock: () -> Long = System::currentTimeMillis,
    memoryShowMs: Long = rules.difficulty.memoryShowMs,
    /** Texte du bouton de sortie : « Retour à la pause » quand le jeu est lancé depuis l'écran de blocage. */
    homeLabel: String = "Retour à l'accueil",
    /** En-tête : « Antiscroll · jeu » (mode hardcore) ou « Antiscroll · mini-jeu » (mode classique). */
    header: String = "Antiscroll · jeu",
) {
    var series by remember { mutableStateOf(rules.newSeries(clock())) }
    var now by remember { mutableLongStateOf(clock()) }
    var lastFailure by remember { mutableStateOf<SeriesStep.Reason?>(null) }
    var unlocked by remember { mutableStateOf(false) }

    fun handle(step: SeriesStep?) {
        when (step) {
            null -> Unit
            is SeriesStep.Next -> series = step.series
            is SeriesStep.Restart -> { series = step.series; lastFailure = step.reason }
            SeriesStep.Unlocked -> if (!unlocked) { unlocked = true; onUnlocked() }
        }
        now = clock()
    }

    LaunchedEffect(series.attempt) {
        while (!unlocked) {
            delay(250)
            now = clock()
            handle(rules.onTick(series, now))
        }
    }
    val solved = { handle(rules.onSolved(series, clock())) }
    // Erreur : la bonne réponse reste affichée MISS_SHOW_MS (pour progresser), puis nouvelle série.
    // Liée à l'essai en cours : si le temps s'écoule entre-temps, elle disparaît avec lui.
    var miss by remember { mutableStateOf<Pair<Int, String>?>(null) }
    val failed: (String) -> Unit = { correction -> if (miss == null) miss = series.attempt to correction }
    LaunchedEffect(miss) {
        val (attempt, _) = miss ?: return@LaunchedEffect
        delay(MISS_SHOW_MS)
        if (series.attempt == attempt) handle(rules.onFailed(series, clock()))
        miss = null
    }
    val correction = miss?.takeIf { it.first == series.attempt }?.second
    val left = series.remainingMs(now)

    Column(
        Modifier.fillMaxSize().background(BlockColors.background).padding(horizontal = 24.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GameText(header, color = GameColors.muted, weight = FontWeight.Bold, size = 14.sp, modifier = Modifier.weight(1f))
            // Une partie d'un seul défi (onglet Jeux) n'affiche pas « Défi 1 / 1 ».
            if (series.size > 1) GameText("Défi ${series.step} / ${series.size}", color = GameColors.muted, weight = FontWeight.Bold, size = 14.sp, modifier = Modifier.testTag("puzzle-step"))
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(4.dp)).background(GameColors.line)) {
                Box(Modifier.fillMaxWidth(left.toFloat() / series.timeLimitMs).height(8.dp).clip(RoundedCornerShape(4.dp)).background(BlockColors.ring))
            }
            GameText(formatCountdown(left), size = 18.sp, weight = FontWeight.ExtraBold, modifier = Modifier.testTag("puzzle-timer"))
        }
        if (correction != null) {
            GameText("Raté. $correction", color = MissColor, size = 15.sp, weight = FontWeight.Bold, modifier = Modifier.testTag("puzzle-correction"))
        } else lastFailure?.let {
            GameText(
                if (it == SeriesStep.Reason.TIME_UP) "Temps écoulé : nouvelle série." else "Raté : nouvelle série.",
                color = BlockColors.ring, size = 14.sp, weight = FontWeight.Bold, modifier = Modifier.testTag("puzzle-restart"),
            )
        }
        // Défile sur les petits écrans ou avec une grande police : aucun bouton n'est coupé.
        Box(Modifier.weight(1f)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            // Clé : chaque nouveau défi (ou nouvelle série) repart d'un état vierge.
            key(series.attempt, series.index) {
                GameText(series.current.kind.title, size = 28.sp, weight = FontWeight.ExtraBold, modifier = Modifier.testTag("puzzle-title"))
                when (val p = series.current) {
                    is Arithmetic -> ArithmeticGame(p, solved, failed)
                    is NumberSequence -> SequenceGame(p, solved, failed)
                    is MemoryGrid -> MemoryGame(p, solved, failed, memoryShowMs)
                    is NumberOrder -> NumberOrderGame(p, solved, failed)
                    is Anagram -> AnagramGame(p, solved, failed)
                    is FlagMatch -> FlagMatchGame(p, solved, failed)
                    is WorldMapQuiz -> WorldMapGame(p, solved, failed)
                    is CapitalQuiz -> CapitalsGame(p, solved, failed)
                    is Chronology -> ChronologyGame(p, solved, failed)
                    is StroopQuiz -> StroopGame(p, solved, failed)
                    is GreenLight -> GreenLightGame(p, solved, failed, clock)
                }
            }
        }
            // Pendant l'affichage de la bonne réponse, les appuis sur le jeu sont ignorés.
            if (correction != null) {
                Box(Modifier.matchParentSize().testTag("puzzle-input-lock").pointerInput(Unit) {
                    awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } }
                })
            }
        }
        OutlinedButton(
            onClick = onHome,
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, GameColors.line),
        ) { GameText(homeLabel, size = 15.sp, weight = FontWeight.Bold) }
    }
}

@Composable
internal fun GameText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = BlockColors.ink,
    size: TextUnit = 16.sp,
    weight: FontWeight = FontWeight.Normal,
    align: TextAlign? = null,
) = Text(text, modifier, color = color, fontSize = size, fontWeight = weight, fontFamily = Manrope, textAlign = align)

@Composable
internal fun Instruction(text: String) = GameText(text, color = GameColors.muted, size = 15.sp)

/** Tuile de jeu : bouton arrondi, plein (bleu clair) quand [on]. */
@Composable
internal fun Tile(
    label: String,
    tag: String,
    modifier: Modifier = Modifier,
    on: Boolean = false,
    enabled: Boolean = true,
    size: TextUnit = 24.sp,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(56.dp).testTag(tag),
        shape = RoundedCornerShape(16.dp),
        // Pas de marge interne : « 20 » ou « Valider » tiennent même dans une tuile étroite.
        contentPadding = PaddingValues(horizontal = 2.dp),
        border = BorderStroke(1.dp, if (on) BlockColors.ring else GameColors.line),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (on) BlockColors.ring else GameColors.tile,
            contentColor = if (on) BlockColors.background else BlockColors.ink,
            disabledContainerColor = if (on) BlockColors.ring else GameColors.tile.copy(alpha = .4f),
            disabledContentColor = if (on) BlockColors.background else BlockColors.ink.copy(alpha = .35f),
        ),
    ) { Text(label, fontSize = size, fontWeight = FontWeight.ExtraBold, fontFamily = Manrope, maxLines = 1, softWrap = false) }
}

@Composable
internal fun <T> TileGrid(items: List<T>, columns: Int, cell: @Composable (T, Modifier) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { cell(it, Modifier.weight(1f)) }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
internal fun Panel(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(GameColors.tile)
            .border(1.dp, GameColors.line, RoundedCornerShape(24.dp)).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) { content() }
}

/* ---------- 1. Calcul mental ---------- */

@Composable
private fun ArithmeticGame(p: Arithmetic, onSolved: () -> Unit, onFailed: (String) -> Unit) {
    var input by remember { mutableStateOf("") }
    Instruction("Résous le calcul et valide.")
    Panel {
        GameText(p.question, size = 36.sp, weight = FontWeight.ExtraBold, align = TextAlign.Center, modifier = Modifier.testTag("arith-question"))
        AnswerBox(input)
    }
    Keypad(input, { input = it }) { if (p.check(input)) onSolved() else onFailed("${p.question} = ${p.answer}") }
}

@Composable
private fun AnswerBox(input: String) {
    Box(
        Modifier.width(160.dp).height(50.dp).clip(RoundedCornerShape(14.dp)).background(BlockColors.background)
            .border(2.dp, BlockColors.ring, RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center,
    ) { GameText(input.ifEmpty { "?" }, size = 28.sp, weight = FontWeight.ExtraBold, modifier = Modifier.testTag("arith-input")) }
}

/** Pavé numérique : chiffres, effacer, OK. */
@Composable
private fun Keypad(input: String, onInput: (String) -> Unit, onOk: () -> Unit) {
    val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "⌫", "0", "OK")
    TileGrid(keys, 3) { k, m ->
        when (k) {
            "⌫" -> Tile(k, "key-del", m, size = 20.sp) { onInput(input.dropLast(1)) }
            "OK" -> Tile(k, "key-ok", m, on = input.isNotEmpty(), enabled = input.isNotEmpty(), size = 18.sp, onClick = onOk)
            else -> Tile(k, "key-$k", m) { if (input.length < 4) onInput(input + k) }
        }
    }
}

/* ---------- 2. Suite logique ---------- */

@Composable
private fun SequenceGame(p: NumberSequence, onSolved: () -> Unit, onFailed: (String) -> Unit) {
    var input by remember { mutableStateOf("") }
    Instruction(if (p.freeInput) "Quel nombre vient ensuite ? Tape-le." else "Quel nombre vient ensuite ?")
    Panel {
        GameText(
            (p.terms.map { it.toString() } + "?").joinToString("   "),
            size = 24.sp, weight = FontWeight.ExtraBold, align = TextAlign.Center, modifier = Modifier.testTag("sequence-terms"),
        )
        if (p.freeInput) AnswerBox(input)
    }
    if (p.freeInput) {
        Keypad(input, { input = it }) { if (p.check(input)) onSolved() else onFailed("Il fallait ${p.answer}.") }
    } else {
        TileGrid(p.options, 2) { o, m ->
            Tile(o.toString(), "option-$o", m) { if (p.check(o)) onSolved() else onFailed("Il fallait ${p.answer}.") }
        }
    }
}

/* ---------- 3. Mémoire de cases ---------- */

@Composable
private fun MemoryGame(p: MemoryGrid, onSolved: () -> Unit, onFailed: (String) -> Unit, showMs: Long) {
    var showing by remember { mutableStateOf(true) }
    val tapped = remember { mutableStateListOf<Int>() }
    /** Case éteinte touchée : on rallume les bonnes cases et on marque l'erreur d'une croix. */
    var wrong by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(Unit) { delay(showMs); showing = false }
    Instruction(if (showing) "Retiens les cases allumées…" else "Touche les ${p.lit.size} cases qui étaient allumées.")
    TileGrid((0 until p.cells).toList(), p.columns) { i, m ->
        val on = if (showing || wrong != null) i in p.lit else i in tapped
        Box(
            m.aspectRatio(1f).testTag("cell-$i"),
        ) {
            Tile(if (wrong == i) "✕" else "", "cell-btn-$i", Modifier.fillMaxSize(), on = on, enabled = !showing && i !in tapped) {
                if (!p.isCorrectTap(i)) { wrong = i; onFailed("Les bonnes cases sont rallumées.") }
                else {
                    tapped += i
                    if (p.isComplete(tapped.toSet())) onSolved()
                }
            }
        }
    }
}

/* ---------- 4. Nombres dans l'ordre ---------- */

@Composable
private fun NumberOrderGame(p: NumberOrder, onSolved: () -> Unit, onFailed: (String) -> Unit) {
    var done by remember { mutableIntStateOf(0) }
    Instruction(
        if (p.order.all { it.toIntOrNull() != null }) "Touche les nombres de 1 à ${p.count}, dans l'ordre."
        else "Alterne nombres et lettres : ${p.order.take(4).joinToString(", ")}…",
    )
    GameText("$done / ${p.count}", color = GameColors.muted, size = 14.sp, modifier = Modifier.testTag("order-progress"))
    TileGrid(p.layout, if (p.count > 12) 4 else 3) { label, m ->
        val tapped = p.order.indexOf(label) < done
        Tile(label, "num-$label", m, on = tapped, enabled = !tapped, size = 22.sp) {
            if (!p.isCorrectTap(done, label)) onFailed("Il fallait toucher ${p.order[done]}.")
            else {
                done++
                if (done == p.count) onSolved()
            }
        }
    }
}

/* ---------- 5. Mot mélangé ---------- */

@Composable
private fun AnagramGame(p: Anagram, onSolved: () -> Unit, onFailed: (String) -> Unit) {
    /** Indices des lettres choisies, dans l'ordre. */
    val picked = remember { mutableStateListOf<Int>() }
    Instruction("Remets les lettres dans l'ordre pour retrouver le mot.")
    Panel {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            p.letters.indices.forEach { slot ->
                Box(
                    Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(10.dp)).background(BlockColors.background)
                        .border(1.dp, GameColors.line, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center,
                ) { GameText(picked.getOrNull(slot)?.let { p.letters[it].toString() } ?: "", size = 20.sp, weight = FontWeight.ExtraBold) }
            }
        }
    }
    TileGrid(p.letters.indices.toList(), if (p.letters.size > 8) 5 else 4) { i, m ->
        Tile(p.letters[i].toString(), "letter-$i", m, enabled = i !in picked) { picked += i }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Tile("Effacer", "anagram-del", Modifier.weight(1f), size = 16.sp, enabled = picked.isNotEmpty()) { picked.removeAt(picked.lastIndex) }
        Tile("Valider", "anagram-ok", Modifier.weight(1f), on = picked.size == p.letters.size, size = 16.sp, enabled = picked.size == p.letters.size) {
            if (p.check(picked.map { p.letters[it] }.joinToString("")))  onSolved() else onFailed("Le mot était ${p.word}.")
        }
    }
}
