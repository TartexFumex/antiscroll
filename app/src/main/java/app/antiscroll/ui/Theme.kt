package app.antiscroll.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import app.antiscroll.core.MonitoredApp

/** Couleurs des maquettes du brief. */
val Red = Color(0xFFE6261F)
val Ink = Color(0xFF121317)

@Immutable
data class Palette(
    val background: Color,
    val card: Color,
    val ink: Color,
    val muted: Color,
    val track: Color,
    val bar: Color,
    val alertCard: Color,
    val chip: Color,
    val chipOn: Color,
    val chipOnText: Color,
    val divider: Color,
)

val LightPalette = Palette(
    background = Color(0xFFF7F7F8), card = Color.White, ink = Ink, muted = Color(0xFF6B707B),
    track = Color(0xFFE9EAEE), bar = Color(0xFFD9DBE0), alertCard = Color(0xFFFFF4F3),
    chip = Color(0xFFECECEF), chipOn = Ink, chipOnText = Color.White, divider = Color(0xFFE6E7EA),
)

val DarkPalette = Palette(
    background = Color(0xFF101216), card = Color(0xFF1B1E24), ink = Color(0xFFF2F3F5), muted = Color(0xFFA3A9B5),
    track = Color(0xFF2C2F36), bar = Color(0xFF3A3E47), alertCard = Color(0xFF2B1716),
    chip = Color(0xFF2A2E36), chipOn = Color(0xFFF2F3F5), chipOnText = Ink, divider = Color(0xFF262B34),
)

val LocalPalette = staticCompositionLocalOf { LightPalette }

fun MonitoredApp.brandColor(): Color = when (this) {
    MonitoredApp.YOUTUBE -> Color(0xFFFF0033)
    MonitoredApp.INSTAGRAM -> Color(0xFFD62976)
    MonitoredApp.TIKTOK -> Color(0xFF111111)
}

fun MonitoredApp.initials(): String = when (this) {
    MonitoredApp.YOUTUBE -> "YT"
    MonitoredApp.INSTAGRAM -> "IG"
    MonitoredApp.TIKTOK -> "TT"
}

@Composable
fun AntiscrollTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val p = if (dark) DarkPalette else LightPalette
    val scheme = if (dark) {
        darkColorScheme(primary = Red, background = p.background, surface = p.card, onSurface = p.ink, onBackground = p.ink)
    } else {
        lightColorScheme(primary = Red, background = p.background, surface = p.card, onSurface = p.ink, onBackground = p.ink)
    }
    androidx.compose.runtime.CompositionLocalProvider(LocalPalette provides p) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
