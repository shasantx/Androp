package com.shasant.androp.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object AndropColors {
    val ObsidianBg = Color(0xFF000000)
    val SurfaceCard = Color(0xFF0B0D12)
    val SurfaceElevated = Color(0xFF131722)
    val IslandSurface = Color(0xFF06070A)

    val Hairline = Color(0x1CFFFFFF)
    val HairlineStrong = Color(0x2EFFFFFF)

    // Signature Apple AirDrop Blue
    val AirDropBlue = Color(0xFF0A84FF)
    val AirDropBlueBright = Color(0xFF2997FF)
    val AcceptPillBg = Color(0xFF0B2D5B)
    val AcceptPillText = Color(0xFF4DA3FF)
    val AcceptPillBorder = Color(0x4D4DA3FF)

    // Decline Graphite Pill (exact match to iOS AirDrop card)
    val DeclinePillBg = Color(0xFF2C2C2E)
    val DeclinePillText = Color(0xFFFFFFFF)

    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFF8E8E93)

    val Positive = Color(0xFF30D158)
    val Warning = Color(0xFFFF9F0A)
    val Negative = Color(0xFFFF453A)
}

private val AndropDarkScheme = darkColorScheme(
    primary = AndropColors.AirDropBlue,
    onPrimary = Color.White,
    secondary = AndropColors.AirDropBlueBright,
    background = AndropColors.ObsidianBg,
    onBackground = AndropColors.TextPrimary,
    surface = AndropColors.SurfaceCard,
    onSurface = AndropColors.TextPrimary,
    surfaceVariant = AndropColors.SurfaceElevated,
    onSurfaceVariant = AndropColors.TextSecondary,
    outline = AndropColors.Hairline
)

@Composable
fun AndropTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AndropDarkScheme,
        content = content
    )
}
