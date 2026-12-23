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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

private data class BubbleSpec(
    val xFrac: Float,
    val radiusDp: Float,
    val phase: Float,
    val speedMult: Int,
    val swayDp: Float,
    val alpha: Float
)

@Composable
fun WaterBubbleBackground(modifier: Modifier = Modifier) {
    val bubbles = remember {
        listOf(
            BubbleSpec(0.08f, 11f, 0.05f, 1, 10f, 0.52f),
            BubbleSpec(0.16f, 6f, 0.32f, 2, 7f, 0.42f),
            BubbleSpec(0.24f, 16f, 0.68f, 1, 14f, 0.58f),
            BubbleSpec(0.33f, 8f, 0.18f, 2, 9f, 0.45f),
            BubbleSpec(0.42f, 13f, 0.85f, 1, 12f, 0.48f),
            BubbleSpec(0.51f, 7f, 0.48f, 2, 8f, 0.40f),
            BubbleSpec(0.60f, 19f, 0.12f, 1, 16f, 0.55f),
            BubbleSpec(0.68f, 9f, 0.74f, 2, 10f, 0.46f),
            BubbleSpec(0.76f, 14f, 0.39f, 1, 13f, 0.52f),
            BubbleSpec(0.84f, 6f, 0.91f, 2, 7f, 0.42f),
            BubbleSpec(0.91f, 12f, 0.56f, 1, 11f, 0.50f),
            BubbleSpec(0.12f, 18f, 0.81f, 1, 14f, 0.44f),
            BubbleSpec(0.38f, 5f, 0.62f, 2, 6f, 0.38f),
            BubbleSpec(0.56f, 10f, 0.25f, 2, 9f, 0.46f),
            BubbleSpec(0.72f, 21f, 0.03f, 1, 15f, 0.48f),
            BubbleSpec(0.88f, 8f, 0.28f, 2, 8f, 0.44f),
            BubbleSpec(0.28f, 9f, 0.94f, 2, 10f, 0.45f),
            BubbleSpec(0.64f, 6f, 0.53f, 2, 7f, 0.40f)
        )
    }

    val infinite = rememberInfiniteTransition(label = "waterBubbles")
    val t by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 18000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "bubbleProgress"
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Top underwater caustic glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x4545E4FF), Color(0x1817A2D4), Color.Transparent),
                center = Offset(w * 0.5f, -h * 0.05f),
                radius = w * 0.95f
            ),
            radius = w * 0.95f,
            center = Offset(w * 0.5f, -h * 0.05f)
        )

        bubbles.forEach { b ->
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
            drawCircle(
                color = Color(0xFF9DF2FF).copy(alpha = b.alpha * 0.6f),
                radius = r * 0.11f,
                center = Offset(cx + r * 0.28f, cy + r * 0.30f)
            )
        }
    }
}
