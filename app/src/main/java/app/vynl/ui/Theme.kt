package app.vynl.ui

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color

val Amber = Color(0xFFFFB547)
val Bg = Color(0xFF0E0E10)

private val scheme = darkColorScheme(
    primary = Amber,
    onPrimary = Color(0xFF231600),
    primaryContainer = Color(0xFF3D2A00),
    onPrimaryContainer = Color(0xFFFFDDB0),
    secondary = Color(0xFFE0C29A),
    secondaryContainer = Color(0xFF2E2A25),
    onSecondaryContainer = Color(0xFFF0E0CC),
    background = Bg,
    onBackground = Color(0xFFEDE6DE),
    surface = Bg,
    onSurface = Color(0xFFEDE6DE),
    surfaceVariant = Color(0xFF26231F),
    onSurfaceVariant = Color(0xFFC9C0B5),
    surfaceContainer = Color(0xFF17161A),
    surfaceContainerHigh = Color(0xFF1F1E22),
    surfaceContainerHighest = Color(0xFF29282C),
    surfaceContainerLow = Color(0xFF141316),
    outline = Color(0xFF6E665D),
)

@Composable
fun VynlTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, typography = Typography()) {
        CompositionLocalProvider(LocalContentColor provides scheme.onBackground, content = content)
    }
}
