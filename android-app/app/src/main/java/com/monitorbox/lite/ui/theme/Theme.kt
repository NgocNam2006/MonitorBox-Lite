package com.monitorbox.lite.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// PhoneBox exact dark glassmorphic palette
val BgDark = Color(0xFF06080B)
val BgSlate = Color(0xFF151A21)
val CardDark = Color(0xFF12161C) // base surface before alpha
val CardGlass = Color(0x0CFFFFFF) // rgba(255, 255, 255, 0.045)
val CardBorder = Color(0x14FFFFFF) // rgba(255, 255, 255, 0.08)
val HudGridLine = Color(0x00000000) // unused in PhoneBox clean ambient look
val AccentTeal = Color(0xFF2DD4BF)
val AccentCyan = Color(0xFF38BDF8)
val AccentLime = Color(0xFF84CC16)
val AccentPurple = Color(0xFFA78BFA)
val AccentGreen = Color(0xFF22C55E)
val AccentAmber = Color(0xFFF59E0B)
val AccentRed = Color(0xFFEF4444)
val TextPrimary = Color(0xFFEEF2F6)
val TextMuted = Color(0xFF8A94A3)

private val DarkColors = darkColorScheme(
    primary = AccentTeal,
    secondary = AccentCyan,
    background = BgDark,
    surface = CardDark,
    onPrimary = Color.Black,
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    surfaceVariant = Color(0xFF141920),
    onSurfaceVariant = TextMuted
)

@Composable
fun MonitorBoxTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        content = content
    )
}
