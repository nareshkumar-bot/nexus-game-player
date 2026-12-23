package com.nexus.gameplayer.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Legacy tokens kept intact so all existing screens compile cleanly
val MidnightBg = Color(0xFF101426)
val SurfaceCard = Color(0xFF181E38)
val ElectricBlue = Color(0xFFFF7029)
val NeonPurple = Color(0xFFFF9A52)
val GamingCyan = Color(0xFF0EA5E9)
val GamingGreen = Color(0xFF10B981)
val PremiumWhite = Color(0xFFF8FAFC)

data class NexusGlassPalette(
    val isDark: Boolean,
    val bgTop: Color,
    val bgMid: Color,
    val bgBottom: Color,
    val glassSurface: Color,
    val glassElevated: Color,
    val glassBorder: Color,
    val accent: Color,
    val accentSoft: Color,
    val success: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val chipBg: Color,
    val dockBg: Color
)

val LightCrystalGlass = NexusGlassPalette(
    isDark = false,
    bgTop = Color(0xFFFFF7EF),
    bgMid = Color(0xFFFFF4E9),
    bgBottom = Color(0xFFEEF3FC),
    glassSurface = Color(0xCCFFFFFF),
    glassElevated = Color(0xE8FFFFFF),
    glassBorder = Color(0xE6FFFFFF),
    accent = Color(0xFFFF7029),
    accentSoft = Color(0x1FFF7029),
    success = Color(0xFF10B981),
    textPrimary = Color(0xFF141926),
    textSecondary = Color(0xFF647087),
    chipBg = Color(0x99F1F5F9),
    dockBg = Color(0xE0FFFFFF)
)

val DarkObsidianGlass = NexusGlassPalette(
    isDark = true,
    bgTop = Color(0xFF0B1020),
    bgMid = Color(0xFF11182D),
    bgBottom = Color(0xFF090D1A),
    glassSurface = Color(0xAA19233D),
    glassElevated = Color(0xCC212E4F),
    glassBorder = Color(0x38FFFFFF),
    accent = Color(0xFFFF7A24),
    accentSoft = Color(0x2EFF7A24),
    success = Color(0xFF20D6A0),
    textPrimary = Color(0xFFF8FAFC),
    textSecondary = Color(0xFF9AA7C0),
    chipBg = Color(0x8811192E),
    dockBg = Color(0xD9162038)
)

val LocalNexusGlass = staticCompositionLocalOf { LightCrystalGlass }

private val DarkGamingColors = darkColorScheme(
    primary = Color(0xFFFF7A24),
    secondary = Color(0xFFFFA057),
    tertiary = Color(0xFF20D9FF),
    background = Color(0xFF0B1020),
    surface = Color(0xFF162038),
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = Color(0xFFF8FAFC),
    onSurface = Color(0xFFF8FAFC)
)

private val LightGamingColors = lightColorScheme(
    primary = Color(0xFFFF7029),
    secondary = Color(0xFFFF9A52),
    tertiary = Color(0xFF0EA5E9),
    background = Color(0xFFFFF7EF),
    surface = Color.White,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = Color(0xFF141926),
    onSurface = Color(0xFF141926)
)

@Composable
fun NexusTheme(darkTheme: Boolean = false, content: @Composable () -> Unit) {
    val palette = if (darkTheme) DarkObsidianGlass else LightCrystalGlass
    CompositionLocalProvider(LocalNexusGlass provides palette) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkGamingColors else LightGamingColors,
            content = content
        )
    }
}
