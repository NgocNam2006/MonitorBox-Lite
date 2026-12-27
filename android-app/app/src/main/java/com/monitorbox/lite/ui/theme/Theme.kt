package com.monitorbox.lite.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BgDark = Color(0xFF090D14)
val CardDark = Color(0xFF111827)
val CardBorder = Color(0xFF1F2937)
val AccentCyan = Color(0xFF38BDF8)
val AccentGreen = Color(0xFF22C55E)
val AccentAmber = Color(0xFFF59E0B)
val AccentRed = Color(0xFFEF4444)
val TextPrimary = Color(0xFFF9FAFB)
val TextMuted = Color(0xFF9CA3AF)

private val DarkColors = darkColorScheme(
    primary = AccentCyan,
    secondary = AccentGreen,
    background = BgDark,
    surface = CardDark,
    onPrimary = Color.Black,
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    surfaceVariant = Color(0xFF1E293B),
    onSurfaceVariant = TextMuted
)

@Composable
fun MonitorBoxTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        content = content
    )
}
