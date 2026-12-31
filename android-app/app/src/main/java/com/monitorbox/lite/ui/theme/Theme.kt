package com.monitorbox.lite.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Glassmorphic dark-plum & crisp frosted border palette (matches reference photo)
val BgDark = Color(0xFF0A090E)
val BgSlate = Color(0xFF13151C)
val CardDark = Color(0xFF1A1822)
val CardGlass = Color(0x16FFFFFF)   // translucent frosted card fill
val CardBorder = Color(0x3BFFFFFF)  // crisp subtle white glass outline
val HudGridLine = Color(0x00000000)
val AccentTeal = Color(0xFF2DD4BF)
val AccentCyan = Color(0xFF38BDF8)
val AccentLime = Color(0xFFA3E635)
val AccentPurple = Color(0xFFC4B5FD)
val AccentRose = Color(0xFFF472B6)
val AccentGreen = Color(0xFF22C55E)
val AccentAmber = Color(0xFFF59E0B)
val AccentRed = Color(0xFFEF4444)
val TextPrimary = Color(0xFFF5F7FA)
val TextMuted = Color(0xFFA6AEBC)

private val DarkColors = darkColorScheme(
    primary = AccentTeal,
    secondary = AccentCyan,
    background = BgDark,
    surface = CardDark,
    onPrimary = Color.Black,
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    surfaceVariant = Color(0xFF1A1924),
    onSurfaceVariant = TextMuted
)

@Composable
fun MonitorBoxTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        content = content
    )
}
