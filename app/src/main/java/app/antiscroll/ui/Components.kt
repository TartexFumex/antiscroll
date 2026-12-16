package app.antiscroll.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.antiscroll.core.MonitoredApp

private val CardShape = RoundedCornerShape(22.dp)

@Composable
fun ScreenTitle(text: String) {
    Text(text, color = LocalPalette.current.ink, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold,
        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
}

@Composable
fun AsCard(
    modifier: Modifier = Modifier,
    color: Color = LocalPalette.current.card,
    /** Carte grisée : réglage sans effet dans le mode actuel. */
    dimmed: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier.alpha(if (dimmed) 0.4f else 1f).fillMaxWidth().clip(CardShape).background(color).padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        content = content,
    )
}

@Composable
fun SmallText(text: String, color: Color = LocalPalette.current.muted, size: TextUnit = 13.sp) =
    Text(text, color = color, fontSize = size)

/** Petit logo de l'appli, blanc sur sa couleur de marque. */
@Composable
fun AppIcon(app: MonitoredApp, size: Dp = 40.dp) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size * 0.3f)).background(app.brandColor()),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(app.logoRes()),
            contentDescription = "Logo ${app.label}",
            tint = Color.White,
            modifier = Modifier.size(size * 0.56f).testTag("logo-${app.name}"),
        )
    }
}

@Composable
fun ProgressBar(fraction: Float, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Box(modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).background(p.track)) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight().clip(RoundedCornerShape(5.dp)).background(p.accent))
    }
}

@Composable
fun AccentSwitch(checked: Boolean, onChange: (Boolean) -> Unit, tag: String, enabled: Boolean = true) {
    val p = LocalPalette.current
    Switch(
        checked = checked, onCheckedChange = onChange, modifier = Modifier.testTag(tag), enabled = enabled,
        colors = SwitchDefaults.colors(
            checkedTrackColor = p.accent, checkedThumbColor = Color.White, checkedBorderColor = p.accent,
            uncheckedTrackColor = p.track, uncheckedThumbColor = Color.White, uncheckedBorderColor = p.track,
            disabledCheckedTrackColor = p.track, disabledCheckedThumbColor = p.card, disabledCheckedBorderColor = p.track,
            disabledUncheckedTrackColor = p.track, disabledUncheckedThumbColor = p.card, disabledUncheckedBorderColor = p.track,
        ),
    )
}

@Composable
fun AccentSlider(
    value: Float, range: ClosedFloatingPointRange<Float>, steps: Int, tag: String,
    enabled: Boolean = true, onChange: (Float) -> Unit,
) {
    Slider(
        value = value, onValueChange = onChange, valueRange = range, steps = steps, modifier = Modifier.testTag(tag), enabled = enabled,
        colors = SliderDefaults.colors(
            thumbColor = Color.White, activeTrackColor = LocalPalette.current.accent, inactiveTrackColor = LocalPalette.current.track,
            activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent,
            disabledThumbColor = LocalPalette.current.track, disabledActiveTrackColor = LocalPalette.current.muted,
            disabledInactiveTrackColor = LocalPalette.current.track,
            disabledActiveTickColor = Color.Transparent, disabledInactiveTickColor = Color.Transparent,
        ),
    )
}

@Composable
fun Chip(label: String, selected: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(
        Modifier.clip(RoundedCornerShape(50)).background(if (selected) p.chipOn else p.chip)
            .clickable(enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) { Text(label, color = if (selected) p.chipOnText else p.ink, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false) }
}

/** Rangée de puces qui passe à la ligne quand l'écran est étroit (petit téléphone, grande police). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChipRow(content: @Composable () -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth().padding(top = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) { content() }
}

@Composable
fun LabelValueRow(label: String, value: String, extra: @Composable RowScope.() -> Unit = {}) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = p.ink, modifier = Modifier.weight(1f), fontSize = 16.sp)
        Text(value, color = p.ink, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
        extra()
    }
}

@Composable
fun BottomTabs(selected: Int, onSelect: (Int) -> Unit) {
    val p = LocalPalette.current
    Column {
        Box(Modifier.fillMaxWidth().height(1.dp).background(p.divider))
        Row(Modifier.fillMaxWidth().background(p.background).padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceAround) {
            TABS.forEachIndexed { i, (label, icon) ->
                val on = i == selected
                val color = if (on) p.accent else p.muted
                // Largeur partagée : les 4 onglets tiennent sur un petit écran avec une grande police.
                Column(
                    Modifier.weight(1f).padding(horizontal = 2.dp).clip(RoundedCornerShape(16.dp))
                        .clickable(role = Role.Tab) { onSelect(i) }.testTag("tab-$i")
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Box(
                        Modifier.clip(RoundedCornerShape(50)).background(if (on) p.accentSoft else Color.Transparent)
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                    ) {
                        Icon(painterResource(icon), contentDescription = null, tint = color,
                            modifier = Modifier.size(22.dp).testTag("tab-icon-$i"))
                    }
                    Text(label, color = color, fontSize = 12.sp, fontWeight = if (on) FontWeight.ExtraBold else FontWeight.SemiBold,
                        maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

/** Onglets du bas, dans l'ordre de [TABS]. */
const val TAB_HOME = 0
const val TAB_APPS = 1
const val TAB_GAMES = 2
const val TAB_LIMITS = 3

val TABS = listOf(
    "Accueil" to app.antiscroll.R.drawable.ic_nav_home,
    "Apps" to app.antiscroll.R.drawable.ic_nav_apps,
    "Jeux" to app.antiscroll.R.drawable.ic_nav_games,
    "Limites" to app.antiscroll.R.drawable.ic_nav_limits,
)
