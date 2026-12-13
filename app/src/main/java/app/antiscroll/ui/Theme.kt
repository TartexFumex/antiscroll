package app.antiscroll.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import app.antiscroll.R
import app.antiscroll.core.MonitoredApp

/** Design « Calme » validé : sable, bleu canard, coins très arrondis, Manrope. */
@Immutable
data class Palette(
    val background: Color,
    val card: Color,
    val ink: Color,
    val muted: Color,
    val accent: Color,
    val accentSoft: Color,
    val track: Color,
    val chip: Color,
    val chipOn: Color,
    val chipOnText: Color,
    val divider: Color,
)

val CalmeLight = Palette(
    background = Color(0xFFF3EEE5), card = Color.White, ink = Color(0xFF1D2B2C), muted = Color(0xFF5E6A6A),
    accent = Color(0xFF0F6E6E), accentSoft = Color(0xFFE9F2F1), track = Color(0xFFE3DDD2),
    chip = Color(0xFFE3DDD2), chipOn = Color(0xFF1D2B2C), chipOnText = Color(0xFFF3EEE5), divider = Color(0xFFE3DDD2),
)

val CalmeDark = Palette(
    background = Color(0xFF0F1E1F), card = Color(0xFF172A2B), ink = Color(0xFFF3EEE5), muted = Color(0xFFA9B5B3),
    accent = Color(0xFF6FC2B8), accentSoft = Color(0xFF173634), track = Color(0xFF2A3B3C),
    chip = Color(0xFF2A3B3C), chipOn = Color(0xFFF3EEE5), chipOnText = Color(0xFF0F1E1F), divider = Color(0xFF243536),
)

/** Écran de blocage : toujours sur fond bleu canard profond. */
object BlockColors {
    val background = Color(0xFF0F3D3E)
    val ink = Color(0xFFF3EEE5)
    val ring = Color(0xFF6FC2B8)
    val track = Color(0x26F3EEE5)
    val button = Color(0xFFF3EEE5)
    val buttonText = Color(0xFF0F3D3E)
}

val LocalPalette = staticCompositionLocalOf { CalmeLight }

@OptIn(ExperimentalTextApi::class)
private fun manrope(w: Int) = Font(R.font.manrope, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))

@OptIn(ExperimentalTextApi::class)
val Manrope = FontFamily(manrope(400), manrope(500), manrope(600), manrope(700), manrope(800))

fun MonitoredApp.brandColor(): Color = when (this) {
    MonitoredApp.YOUTUBE -> Color(0xFFFF0033)
    MonitoredApp.INSTAGRAM -> Color(0xFFD62976)
    MonitoredApp.TIKTOK -> Color(0xFF111111)
}

fun MonitoredApp.logoRes(): Int = when (this) {
    MonitoredApp.YOUTUBE -> R.drawable.logo_youtube
    MonitoredApp.INSTAGRAM -> R.drawable.logo_instagram
    MonitoredApp.TIKTOK -> R.drawable.logo_tiktok
}

@Composable
fun AntiscrollTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val p = if (dark) CalmeDark else CalmeLight
    val scheme = if (dark) {
        darkColorScheme(primary = p.accent, background = p.background, surface = p.card, onSurface = p.ink, onBackground = p.ink)
    } else {
        lightColorScheme(primary = p.accent, background = p.background, surface = p.card, onSurface = p.ink, onBackground = p.ink)
    }
    val base = Typography()
    val type = Typography(
        bodyLarge = base.bodyLarge.copy(fontFamily = Manrope),
        bodyMedium = base.bodyMedium.copy(fontFamily = Manrope),
        bodySmall = base.bodySmall.copy(fontFamily = Manrope),
        labelLarge = base.labelLarge.copy(fontFamily = Manrope),
        labelMedium = base.labelMedium.copy(fontFamily = Manrope),
        titleLarge = base.titleLarge.copy(fontFamily = Manrope),
        headlineMedium = base.headlineMedium.copy(fontFamily = Manrope),
    )
    CompositionLocalProvider(LocalPalette provides p) {
        MaterialTheme(colorScheme = scheme, typography = type) {
            androidx.compose.material3.ProvideTextStyle(TextStyle(fontFamily = Manrope), content)
        }
    }
}
