package app.antiscroll.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Red = Color(0xFFE6261F)

@Composable
fun AntiscrollTheme(content: @Composable () -> Unit) {
    val colors = if (isSystemInDarkTheme()) {
        darkColorScheme(primary = Red, background = Color(0xFF101216), surface = Color(0xFF1B1E24))
    } else {
        lightColorScheme(primary = Red, background = Color(0xFFF7F7F8), surface = Color.White)
    }
    MaterialTheme(colorScheme = colors, content = content)
}
