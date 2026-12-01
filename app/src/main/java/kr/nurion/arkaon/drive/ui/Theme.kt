package kr.nurion.arkaon.drive.ui

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color

private val Night = darkColorScheme(
    primary = Color(0xFF8CF1D7),
    onPrimary = Color(0xFF082F35),
    secondary = Color(0xFF17605E),
    onSecondary = Color(0xFFF3F8F6),
    background = Color(0xFF081921),
    onBackground = Color(0xFFF3F8F6),
    surface = Color(0xFF15343B),
    onSurface = Color(0xFFF3F8F6),
    onSurfaceVariant = Color(0xFFA8C9CB),
    error = Color(0xFFFF8A62),
    outline = Color(0xFF2B494E)
)

@Composable
fun ArkaonTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Night) {
        CompositionLocalProvider(LocalContentColor provides Night.onBackground, content = content)
    }
}
