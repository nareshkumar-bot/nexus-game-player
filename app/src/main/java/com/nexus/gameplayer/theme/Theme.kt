package com.nexus.gameplayer.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

val MidnightBg = Color(0xFF04111E)
val SurfaceCard = Color(0xFF0D283E)
val ElectricBlue = Color(0xFF1E7BFF)
val NeonPurple = Color(0xFF00C6FF)
val GamingCyan = Color(0xFF20E3FF)
val GamingGreen = Color(0xFF14E8B6)
val PremiumWhite = Color(0xFFF2FAFF)

data class NexusGlassPalette(
    val isDark: Boolean,
    val bgTop: Color,
    val bgMid: Color,
    val bgBottom: Color,
    val glassSurface: Color,
    val glassElevated: Color,
    val glassBorder: Color,
    val accent: Color,
    val accentDeep: Color,
    val accentSoft: Color,
    val success: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val chipBg: Color,
    val dockBg: Color
)

val DeepAquaGlass = NexusGlassPalette(
    isDark = true,
    bgTop = Color(0xFF0D486B),
    bgMid = Color(0xFF072338),
    bgBottom = Color(0xFF030E1A),
    glassSurface = Color(0x3664C8F0),
    glassElevated = Color(0x4D7AD8FF),
    glassBorder = Color(0x709CEBFF),
    accent = Color(0xFF20E3FF),
    accentDeep = Color(0xFF1A78FF),
    accentSoft = Color(0x2E20E3FF),
    success = Color(0xFF18E6B3),
    textPrimary = Color(0xFFF2FAFF),
    textSecondary = Color(0xFF9AC5DC),
    chipBg = Color(0x38082236),
    dockBg = Color(0x880B273D)
)

val LightCrystalGlass = NexusGlassPalette(
    isDark = false,
    bgTop = Color(0xFFDDF5FF),
    bgMid = Color(0xFFECF8FF),
    bgBottom = Color(0xFFD5ECFA),
    glassSurface = Color(0xB8FFFFFF),
    glassElevated = Color(0xDEFFFFFF),
    glassBorder = Color(0xCC7AD8FF),
    accent = Color(0xFF0095D9),
    accentDeep = Color(0xFF1A78FF),
    accentSoft = Color(0x2200A6ED),
    success = Color(0xFF0BB88E),
    textPrimary = Color(0xFF0A2236),
    textSecondary = Color(0xFF476980),
    chipBg = Color(0x80CBEAF8),
    dockBg = Color(0xD9F0FAFF)
)

val DarkObsidianGlass = DeepAquaGlass
val LocalNexusGlass = staticCompositionLocalOf { DeepAquaGlass }

private val DarkGamingColors = darkColorScheme(
    primary = Color(0xFF20E3FF),
    secondary = Color(0xFF1A78FF),
    tertiary = Color(0xFF18E6B3),
    background = Color(0xFF04111E),
    surface = Color(0xFF0C263B),
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = Color(0xFFF2FAFF),
    onSurface = Color(0xFFF2FAFF)
)

private val LightGamingColors = lightColorScheme(
    primary = Color(0xFF0095D9),
    secondary = Color(0xFF1A78FF),
    tertiary = Color(0xFF0BB88E),
    background = Color(0xFFEAF7FF),
    surface = Color.White,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = Color(0xFF0A2236),
    onSurface = Color(0xFF0A2236)
)

@Composable
fun NexusTheme(darkTheme: Boolean = true, content: @Composable () -> Unit) {
    val palette = if (darkTheme) DeepAquaGlass else LightCrystalGlass
    CompositionLocalProvider(LocalNexusGlass provides palette) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkGamingColors else LightGamingColors,
            content = content
        )
    }
}
