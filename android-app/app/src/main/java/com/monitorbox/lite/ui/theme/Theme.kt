package com.monitorbox.lite.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BgDark = Color(0xFF04070A)
val BgSlate = Color(0xFF091017)
val CardDark = Color(0xFF090F15)
val CardBorder = Color(0xFF1E303E)
val HudGridLine = Color(0xFF0E1C26)
val AccentTeal = Color(0xFF2DD4BF)
val AccentCyan = Color(0xFF38BDF8)
val AccentLime = Color(0xFF84CC16)
val AccentPurple = Color(0xFFA78BFA)
val AccentGreen = Color(0xFF22C55E)
val AccentAmber = Color(0xFFF59E0B)
val AccentRed = Color(0xFFEF4444)
val TextPrimary = Color(0xFFF3F6F9)
val TextMuted = Color(0xFF8A97A6)

private val DarkColors = darkColorScheme(
    primary = AccentTeal,
    secondary = AccentCyan,
    background = BgDark,
    surface = CardDark,
    onPrimary = Color.Black,
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    surfaceVariant = Color(0xFF141D26),
    onSurfaceVariant = TextMuted
)

@Composable
fun MonitorBoxTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        content = content
    )
}
