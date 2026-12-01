package kr.nurion.arkaon.drive.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Night = darkColorScheme(
    primary = Color(0xFFE6A23C),
    onPrimary = Color(0xFF231802),
    secondary = Color(0xFFB7D37A),
    onSecondary = Color(0xFF17200C),
    background = Color(0xFF14160F),
    onBackground = Color(0xFFF3ECDF),
    surface = Color(0xFF1C2116),
    onSurface = Color(0xFFF3ECDF),
    onSurfaceVariant = Color(0xFFC9C0AE),
    error = Color(0xFFFF8A62),
    outline = Color(0xFF3A4032)
)

@Composable
fun ArkaonTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Night, content = content)
}
