package com.nexus.gameplayer.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.nexus.gameplayer.theme.LocalNexusGlass
import kotlin.math.PI
import kotlin.math.sin

private data class ParticleSpec(
    val xFrac: Float,
    val radiusDp: Float,
    val phase: Float,
    val speedMult: Int,
    val swayDp: Float,
    val alpha: Float
)

@Composable
fun WaterBubbleBackground(modifier: Modifier = Modifier) {
    val isFire = LocalNexusGlass.current.isFire
    val specs = remember {
        listOf(
            ParticleSpec(0.07f, 11f, 0.05f, 1, 10f, 0.55f),
            ParticleSpec(0.15f, 6f, 0.32f, 2, 7f, 0.48f),
            ParticleSpec(0.23f, 16f, 0.68f, 1, 14f, 0.60f),
            ParticleSpec(0.32f, 8f, 0.18f, 2, 9f, 0.50f),
            ParticleSpec(0.41f, 13f, 0.85f, 1, 12f, 0.52f),
            ParticleSpec(0.50f, 7f, 0.48f, 2, 8f, 0.46f),
            ParticleSpec(0.59f, 18f, 0.12f, 1, 15f, 0.58f),
            ParticleSpec(0.67f, 9f, 0.74f, 2, 10f, 0.50f),
            ParticleSpec(0.76f, 14f, 0.39f, 1, 13f, 0.54f),
            ParticleSpec(0.84f, 6f, 0.91f, 2, 7f, 0.48f),
            ParticleSpec(0.92f, 12f, 0.56f, 1, 11f, 0.55f),
            ParticleSpec(0.12f, 17f, 0.81f, 1, 14f, 0.46f),
            ParticleSpec(0.38f, 5f, 0.62f, 2, 6f, 0.42f),
            ParticleSpec(0.56f, 10f, 0.25f, 2, 9f, 0.50f),
            ParticleSpec(0.72f, 20f, 0.03f, 1, 15f, 0.50f),
            ParticleSpec(0.88f, 8f, 0.28f, 2, 8f, 0.46f),
            ParticleSpec(0.28f, 9f, 0.94f, 2, 10f, 0.48f),
            ParticleSpec(0.64f, 6f, 0.53f, 2, 7f, 0.44f)
        )
    }

    val infinite = rememberInfiniteTransition(label = "bgParticles")
    val t by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isFire) 11000 else 18000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "bgProgress"
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        if (!isFire) {
            // WATER MODE: Underwater caustic top light + rising water bubbles
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x4545E4FF), Color(0x1817A2D4), Color.Transparent),
                    center = Offset(w * 0.5f, -h * 0.05f),
                    radius = w * 0.95f
                ),
                radius = w * 0.95f,
                center = Offset(w * 0.5f, -h * 0.05f)
            )

            specs.forEach { b ->
                val p = (b.phase + t * b.speedMult) % 1f
                val r = b.radiusDp.dp.toPx()
                val sway = sin((p * 2.0 * PI) + b.xFrac * 9.0).toFloat() * b.swayDp.dp.toPx()
                val cx = (w * b.xFrac + sway).coerceIn(r, (w - r).coerceAtLeast(r))
                val cy = h * (1.08f - p * 1.18f)

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0x0AFFFFFF),
                            Color(0x1F5EE8FF).copy(alpha = b.alpha * 0.35f),
                            Color(0x708CF2FF).copy(alpha = b.alpha * 0.75f)
                        ),
                        center = Offset(cx, cy),
                        radius = r
                    ),
                    radius = r,
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = Color(0xA6C4F8FF).copy(alpha = b.alpha),
                    radius = r,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.1.dp.toPx())
                )
                drawCircle(
                    color = Color.White.copy(alpha = b.alpha * 0.9f),
                    radius = r * 0.24f,
                    center = Offset(cx - r * 0.33f, cy - r * 0.33f)
                )
            }
        } else {
            // FIRE MODE: Blazing inferno glow + flickering flame tongues + rising glowing embers
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x66FF5E00), Color(0x2EFF2A00), Color.Transparent),
                    center = Offset(w * 0.5f, h * 0.98f),
                    radius = w * 0.98f
                ),
                radius = w * 0.98f,
                center = Offset(w * 0.5f, h * 0.98f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x38FF8C24), Color(0x14FF3D00), Color.Transparent),
                    center = Offset(w * 0.5f, h * 0.45f),
                    radius = w * 0.85f
                ),
                radius = w * 0.85f,
                center = Offset(w * 0.5f, h * 0.45f)
            )

            // Flickering fire tongues along bottom & edges
            for (i in 0..8) {
                val baseX = w * (i / 8f)
                val wave = sin((t * 4.0 * PI) + i * 1.35).toFloat()
                val flameH = h * (0.14f + 0.05f * ((i % 3) + 1) * 0.5f) + wave * 18.dp.toPx()
                val flameW = w * 0.14f
                val tipX = baseX + wave * 16.dp.toPx()
                val path = Path().apply {
                    moveTo(baseX - flameW, h + 10f)
                    quadraticBezierTo(baseX - flameW * 0.4f, h - flameH * 0.55f, tipX, h - flameH)
                    quadraticBezierTo(baseX + flameW * 0.4f, h - flameH * 0.55f, baseX + flameW, h + 10f)
                    close()
                }
                drawPath(
                    path = path,
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0x00FFD15C), Color(0x45FF881A), Color(0x80FF3D00)),
                        startY = h - flameH,
                        endY = h
                    )
                )
            }

            // Rising glowing embers & flame sparks
            specs.forEach { e ->
                val p = (e.phase + t * e.speedMult) % 1f
                val r = (e.radiusDp * 0.55f).dp.toPx()
                val sway = sin((p * 3.0 * PI) + e.xFrac * 11.0).toFloat() * (e.swayDp * 1.3f).dp.toPx()
                val cx = (w * e.xFrac + sway).coerceIn(r, (w - r).coerceAtLeast(r))
                val cy = h * (1.06f - p * 1.15f)
                val fade = (1f - p).coerceIn(0.15f, 1f) * e.alpha

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFFF0A6).copy(alpha = fade),
                            Color(0xFFFF7A1A).copy(alpha = fade * 0.75f),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = r * 2.2f
                    ),
                    radius = r * 2.2f,
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = Color(0xFFFFE58F).copy(alpha = fade),
                    radius = r * 0.48f,
                    center = Offset(cx, cy)
                )
            }
        }
    }
}
