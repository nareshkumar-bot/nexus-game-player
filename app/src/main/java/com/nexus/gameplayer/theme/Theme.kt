package com.nexus.gameplayer.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val ElectricBlue = Color(0xFF3485FF)
val CyanGlow = Color(0xFF00D2FF)

private val DarkGraphiteScheme = darkColorScheme(
    primary = ElectricBlue,
    secondary = CyanGlow,
    background = Color(0xFF202631),
    surface = Color(0xFF303A49),
    onPrimary = Color.White,
    onBackground = Color.White,
    onSurface = Color.White,
    onSurfaceVariant = Color(0xFFAAB4C3)
)

private val LightCleanScheme = lightColorScheme(
    primary = ElectricBlue,
    secondary = Color(0xFF0077FF),
    background = Color(0xFFF4F7FC),
    surface = Color.White,
    onPrimary = Color.White,
    onBackground = Color(0xFF1A1F2B),
    onSurface = Color(0xFF1A1F2B),
    onSurfaceVariant = Color(0xFF64748B)
)

@Composable
fun NexusTheme(darkTheme: Boolean = true, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkGraphiteScheme else LightCleanScheme,
        content = content
    )
}
