package dev.serverpulse.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val ServerPulseDarkScheme = darkColorScheme(
    primary = AccentCyan,
    onPrimary = ObsidianBg,
    secondary = AccentBlue,
    onSecondary = ObsidianBg,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = SurfaceCard,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = BorderSubtle,
    error = StatusRed,
    onError = TextPrimary
)

@Composable
fun ServerPulseTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ServerPulseDarkScheme,
        typography = Typography,
        content = content
    )
}
