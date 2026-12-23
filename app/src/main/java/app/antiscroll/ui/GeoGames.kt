package app.antiscroll.ui

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.antiscroll.core.puzzle.Country
import app.antiscroll.core.puzzle.FlagMatch
import app.antiscroll.core.puzzle.WorldMap
import app.antiscroll.core.puzzle.WorldMapQuiz

/** Couleurs de la carte. */
private object MapColors {
    val sea = Color(0xFF123F40)
    val land = Color(0xFF3F6F6C)
    val border = Color(0xFF123F40)
}

/** Carte et drapeaux lus une fois dans les assets de l'appli (aucun accès réseau). */
internal object GeoAssets {
    @Volatile private var map: WorldMap? = null

    fun map(context: Context): WorldMap = map ?: synchronized(this) {
        map ?: WorldMap.parse(context.assets.open("world.txt").bufferedReader().use { it.readText() }).also { map = it }
    }

    fun flag(context: Context, code: String): ImageBitmap? = runCatching {
        context.assets.open("flags/${code.lowercase()}.webp").use(BitmapFactory::decodeStream)?.asImageBitmap()
    }.getOrNull()
}

/** Bouton portant un nom de pays : jusqu'à trois lignes, pour les noms longs et la grande police. */
@Composable
internal fun NameTile(
    name: String,
    tag: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    done: Boolean = false,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = !done,
        modifier = modifier.heightIn(min = 56.dp).testTag(tag),
        shape = RoundedCornerShape(16.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 6.dp),
        border = BorderStroke(if (selected) 3.dp else 1.dp, if (selected) BlockColors.ink else GameColors.line),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (selected) BlockColors.ring else GameColors.tile,
            contentColor = if (selected) BlockColors.background else BlockColors.ink,
            disabledContainerColor = BlockColors.ring.copy(alpha = .35f),
            disabledContentColor = BlockColors.ink.copy(alpha = .6f),
        ),
    ) {
        WordSafeText(
            name, sizes = if (name.length > 14) listOf(13.sp, 12.sp, 11.sp, 10.sp) else listOf(15.sp, 14.sp, 13.sp, 12.sp, 11.sp, 10.sp),
            lineHeight = 17.sp, maxLines = 3,
        )
    }
}

/**
 * Texte centré qui ne coupe jamais un mot (« Amster-dam ») : prend la plus grande taille de [sizes]
 * où chaque mot tient en largeur, compte tenu de la taille de police du téléphone.
 * Coupure permise après un trait d'union (« Papouasie-|Nouvelle-|Guinée »).
 */
@Composable
internal fun WordSafeText(
    text: String,
    sizes: List<TextUnit>,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    lineHeight: TextUnit = TextUnit.Unspecified,
    maxLines: Int = Int.MAX_VALUE,
    weight: FontWeight = FontWeight.ExtraBold,
) {
    val measurer = rememberTextMeasurer()
    // Mots tels que coupés à l'écran : le trait d'union reste avec le mot qui le précède.
    val words = remember(text) { text.split(Regex("(?<=-)|\\s+")).filter { it.isNotEmpty() } }
    // Pas de BoxWithConstraints : les tuiles des drapeaux demandent des mesures intrinsèques.
    // Un seul Text, dont la taille est choisie à la mesure ; elle ne change qu'avec la largeur dispo.
    var size by remember(text) { mutableStateOf(sizes.first()) }
    Layout(
        content = {
            Text(
                text.replace("-", "-\u200B"), color = color, fontSize = size, fontWeight = weight, fontFamily = Manrope,
                textAlign = TextAlign.Center, maxLines = maxLines,
                lineHeight = if (lineHeight.isSpecified) lineHeight * (size.value / sizes.first().value) else lineHeight,
            )
        },
        modifier = modifier,
    ) { measurables, constraints ->
        if (constraints.hasBoundedWidth) {
            val fit = sizes.firstOrNull { s ->
                words.all { w ->
                    measurer.measure(w, TextStyle(fontSize = s, fontWeight = weight, fontFamily = Manrope), maxLines = 1, softWrap = false).size.width <= constraints.maxWidth * 0.94f
                }
            } ?: sizes.last()
            if (fit != size) size = fit
        }
        val p = measurables.single().measure(constraints.copy(minWidth = 0, minHeight = 0))
        val w = maxOf(p.width, constraints.minWidth)
        val h = maxOf(p.height, constraints.minHeight)
        layout(w, h) { p.place((w - p.width) / 2, (h - p.height) / 2) }
    }
}

/* ---------- 6. Pays et drapeaux ---------- */

@Composable
internal fun FlagMatchGame(p: FlagMatch, onSolved: () -> Unit, onFailed: (String) -> Unit) {
    val context = LocalContext.current
    val flags = remember(p) { p.flags.associate { it.code to GeoAssets.flag(context, it.code) } }
    val matched = remember { mutableStateListOf<String>() }
    var country by remember { mutableStateOf<Country?>(null) }
    var flag by remember { mutableStateOf<Country?>(null) }

    fun tryMatch() {
        val c = country ?: return
        val f = flag ?: return
        country = null
        flag = null
        if (!p.isMatch(c, f)) {
            // On montre la bonne paire : le pays touché et son drapeau, sélectionnés.
            country = c
            flag = p.flags.first { p.isMatch(c, it) }
            return onFailed("Le bon drapeau de ${c.name} est sélectionné.")
        }
        matched += c.code
        if (matched.size == p.size) onSolved()
    }

    Instruction("Touche un pays, puis son drapeau.")
    GameText("${matched.size} / ${p.size}", color = GameColors.muted, size = 14.sp, modifier = Modifier.testTag("flags-progress"))
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        p.countries.indices.forEach { i ->
            val c = p.countries[i]
            val f = p.flags[i]
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NameTile(
                    c.name, "country-${c.code}", Modifier.weight(1f).fillMaxHeight(),
                    selected = country == c, done = c.code in matched,
                ) { country = c; tryMatch() }
                FlagTile(
                    flags[f.code], f.code, Modifier.weight(1f).fillMaxHeight(),
                    selected = flag == f, done = f.code in matched,
                ) { flag = f; tryMatch() }
            }
        }
    }
}

@Composable
private fun FlagTile(image: ImageBitmap?, code: String, modifier: Modifier, selected: Boolean, done: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier
            .alpha(if (done) .3f else 1f)
            .heightIn(min = 56.dp)
            .clip(shape)
            .background(if (selected) BlockColors.ring else GameColors.tile)
            .border(if (selected) 3.dp else 1.dp, if (selected) BlockColors.ink else GameColors.line, shape)
            .clickable(enabled = !done, onClick = onClick)
            .padding(6.dp)
            .testTag("flag-$code"),
        contentAlignment = Alignment.Center,
    ) {
        if (image != null) {
            Image(
                image, contentDescription = "Drapeau",
                modifier = Modifier.height(44.dp).aspectRatio(4f / 3f).clip(RoundedCornerShape(4.dp)),
                contentScale = ContentScale.FillBounds,
            )
        } else {
            GameText(code, size = 18.sp, weight = FontWeight.ExtraBold)
        }
    }
}

/* ---------- 7. Planisphère ---------- */

@Composable
internal fun WorldMapGame(p: WorldMapQuiz, onSolved: () -> Unit, onFailed: (String) -> Unit) {
    val context = LocalContext.current
    val map = remember { runCatching { GeoAssets.map(context) }.getOrNull() }
    var round by remember { mutableIntStateOf(0) }
    val current = p.rounds[round]

    Instruction("Quel est ce pays ? ${p.streak} à trouver d'affilée.")
    GameText("${round} / ${p.streak}", color = GameColors.muted, size = 14.sp, modifier = Modifier.testTag("map-progress"))
    if (map != null) WorldMapView(map, current.target.code)
    TileGrid(current.options, 2) { o, m ->
        NameTile(o.name, "answer-${o.code}", m) {
            if (!current.check(o)) onFailed("C'était : ${current.target.name}.")
            else if (round + 1 == p.streak) onSolved()
            else round++
        }
    }
}

/** Le planisphère, [target] en surbrillance et entouré ; zoom sur la région si le pays est petit. */
@Composable
private fun WorldMapView(map: WorldMap, target: String) {
    val paths = remember(map) {
        map.shapes.map { s ->
            s.code to Path().apply {
                s.rings.forEach { r ->
                    moveTo(r[0].toFloat(), r[1].toFloat())
                    var i = 2
                    while (i + 1 < r.size) { lineTo(r[i].toFloat(), r[i + 1].toFloat()); i += 2 }
                    close()
                }
            }
        }
    }
    val (left, top, viewW) = remember(target) { map.viewport(target) }
    val shape = map.shape(target)
    val ratio = map.width.toFloat() / map.height
    Canvas(
        Modifier.fillMaxWidth().aspectRatio(ratio).clip(RoundedCornerShape(16.dp)).background(MapColors.sea)
            .border(1.dp, GameColors.line, RoundedCornerShape(16.dp)).testTag("world-map"),
    ) {
        val k = size.width / viewW
        val px = 1f / k
        clipRect {
            scale(k, k, pivot = Offset.Zero) {
                translate(-left, -top) {
                    paths.forEach { (code, path) ->
                        val on = code == target
                        drawPath(path, if (on) BlockColors.ring else MapColors.land)
                        drawPath(path, MapColors.border, style = Stroke(width = .6f * px * density))
                    }
                    if (shape != null && shape.radius < 25) {
                        // Petit pays : un cercle autour pour le repérer.
                        drawCircle(
                            BlockColors.ink,
                            radius = shape.radius + 10 * px * density,
                            center = Offset(shape.cx.toFloat(), shape.cy.toFloat()),
                            style = Stroke(width = 2.5f * px * density),
                        )
                    }
                }
            }
        }
    }
}
