package com.nexus.gameplayer.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val MidnightBg = Color(0xFF101426)
val SurfaceCard = Color(0xFF181E38)
val ElectricBlue = Color(0xFF287BFF)
val NeonPurple = Color(0xFF8B5CF6)
val GamingCyan = Color(0xFF20D9FF)
val GamingGreen = Color(0xFF20D6A0)
val PremiumWhite = Color(0xFFF5F7FF)

private val DarkGamingColors = darkColorScheme(
    primary = ElectricBlue,
    secondary = NeonPurple,
    tertiary = GamingCyan,
    background = MidnightBg,
    surface = SurfaceCard,
    onPrimary = PremiumWhite,
    onSecondary = PremiumWhite,
    onBackground = PremiumWhite,
    onSurface = PremiumWhite
)

private val LightGamingColors = lightColorScheme(
    primary = ElectricBlue,
    secondary = NeonPurple,
    tertiary = GamingCyan,
    background = Color(0xFFF3F6FC),
    surface = Color.White,
    onPrimary = Color.White,
    onBackground = Color(0xFF101426),
    onSurface = Color(0xFF101426)
)

@Composable
fun NexusTheme(darkTheme: Boolean = true, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkGamingColors else LightGamingColors,
        content = content
    )
}
