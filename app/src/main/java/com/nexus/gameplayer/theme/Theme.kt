package com.nexus.gameplayer.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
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
    val isFire: Boolean,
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
    isFire = false,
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
    dockBg = Color(0x940B273D)
)

val FireInfernoGlass = NexusGlassPalette(
    isDark = true,
    isFire = true,
    bgTop = Color(0xFF331105),
    bgMid = Color(0xFF1B0903),
    bgBottom = Color(0xFF0B0402),
    glassSurface = Color(0x3D8A3210),
    glassElevated = Color(0x52B84414),
    glassBorder = Color(0x88FF9642),
    accent = Color(0xFFFF8C2B),
    accentDeep = Color(0xFFFF3D00),
    accentSoft = Color(0x33FF6B1A),
    success = Color(0xFF22E699),
    textPrimary = Color(0xFFFFF6EE),
    textSecondary = Color(0xFFD9A78B),
    chipBg = Color(0x44290D04),
    dockBg = Color(0xA6260D05)
)

val LightCrystalGlass = DeepAquaGlass
val DarkObsidianGlass = FireInfernoGlass
val LocalNexusGlass = staticCompositionLocalOf { DeepAquaGlass }

private val WaterColors = darkColorScheme(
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

private val FireColors = darkColorScheme(
    primary = Color(0xFFFF8C2B),
    secondary = Color(0xFFFF3D00),
    tertiary = Color(0xFFFFC145),
    background = Color(0xFF0B0402),
    surface = Color(0xFF260E06),
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = Color(0xFFFFF6EE),
    onSurface = Color(0xFFFFF6EE)
)

@Composable
fun NexusTheme(fireMode: Boolean = false, content: @Composable () -> Unit) {
    val palette = if (fireMode) FireInfernoGlass else DeepAquaGlass
    CompositionLocalProvider(LocalNexusGlass provides palette) {
        MaterialTheme(
            colorScheme = if (fireMode) FireColors else WaterColors,
            content = content
        )
    }
}
