package com.monitorbox.lite.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BgDark = Color(0xFF04030B)
val BgSlate = Color(0xFF0A0818)
val CardDark = Color(0xFF0A0A16)
val CardBorder = Color(0xFF261E42)
val HudGridLine = Color(0xFF1A1436)
val AccentTeal = Color(0xFF00F0FF)      // Cyber Neon Cyan
val AccentCyan = Color(0xFF38BDF8)
val AccentLime = Color(0xFF39FF14)      // Cyber Acid Green
val AccentPurple = Color(0xFFD946EF)    // Cyber Neon Magenta
val AccentGreen = Color(0xFF00FF9D)     // Cyber Mint
val AccentAmber = Color(0xFFFCEE0A)     // Cyber Yellow
val AccentRed = Color(0xFFFF2A6D)       // Cyber Crimson Pink
val TextPrimary = Color(0xFFF4F6FF)
val TextMuted = Color(0xFF9399B8)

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
