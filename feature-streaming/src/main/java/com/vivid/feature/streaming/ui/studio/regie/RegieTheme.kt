package com.vivid.feature.streaming.ui.studio.regie

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * Broadcast control room (Régie) palette inspired directly by the dark obsidian-navy
 * sports production desk with crisp green, blue, red, and violet accents.
 */
object RegieColors {
    val Canvas = Color(0xFF050814)
    val PanelBg = Color(0xEB0B1121)
    val PanelBgSoft = Color(0xCC0D1426)
    val CardBg = Color(0xFF131B31)
    val CardBgAlt = Color(0xFF18223D)
    val CardBgDisabled = Color(0xFF0F1627)

    val BorderSlate = Color(0xFF28375A)
    val BorderBlue = Color(0xFF3B82F6)
    val BorderGreen = Color(0xFF22C55E)
    val BorderRed = Color(0xFFEF4444)
    val BorderViolet = Color(0xFF8B5CF6)
    val BorderSubtle = Color(0x28FFFFFF)

    val GreenStart = Color(0xFF0F9D4F)
    val GreenEnd = Color(0xFF22E06E)
    val BlueStart = Color(0xFF0E4AB8)
    val BlueEnd = Color(0xFF1D74F5)
    val RedStart = Color(0xFFB91C2C)
    val RedEnd = Color(0xFF7F1222)
    val VioletStart = Color(0xFF6D28D9)
    val VioletEnd = Color(0xFF9333EA)

    val ClockNeon = Color(0xFF22F072)
    val LiveRed = Color(0xFFEF233C)
    val ReplayCyan = Color(0xFF22D3EE)
    val YellowCard = Color(0xFFFACC15)
    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFFA8B3CF)
    val TextMuted = Color(0xFF6E7C9E)

    val StartGreenBrush = Brush.horizontalGradient(listOf(GreenStart, GreenEnd))
    val GoalBlueBrush = Brush.horizontalGradient(listOf(BlueStart, BlueEnd))
    val GoalRedBrush = Brush.horizontalGradient(listOf(RedStart, RedEnd))
    val ReplayVioletBrush = Brush.horizontalGradient(listOf(VioletStart, VioletEnd))
    val PanelGlowBorder = Brush.verticalGradient(
        listOf(
            Color(0x663B82F6),
            Color(0x2628375A),
            Color(0x448B5CF6),
        ),
    )
    val BackgroundBrush = Brush.linearGradient(
        listOf(
            Color(0xFF050A1B),
            Color(0xFF070B18),
            Color(0xFF120A22),
        ),
    )
}
