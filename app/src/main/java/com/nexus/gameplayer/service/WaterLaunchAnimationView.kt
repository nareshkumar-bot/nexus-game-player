package com.nexus.gameplayer.service

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.graphics.drawable.Drawable
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

class WaterLaunchAnimationView(
    context: Context,
    private val gameName: String,
    private val appIcon: Drawable?
) : View(context) {

    private var phase = 0f
    private var animator: ValueAnimator? = null

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val swirlPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val bubbleFill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bubbleRim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#CCF0FCFF")
    }
    private val specPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
    }
    private val hudFill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val hudRim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#998CEBFF")
    }
    private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#5EF0FF")
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
        letterSpacing = 0.10f
    }
    private val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#D8F5FF")
        textAlign = Paint.Align.CENTER
    }
    private val hudTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val hudSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#5AF5CE")
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#18E6B3")
    }

    private val droplets = listOf(
        floatArrayOf(0.18f, 0.72f, 24f, 0.1f),
        floatArrayOf(0.28f, 0.34f, 16f, 0.5f),
        floatArrayOf(0.66f, 0.24f, 28f, 0.2f),
        floatArrayOf(0.76f, 0.62f, 18f, 0.7f),
        floatArrayOf(0.35f, 0.80f, 14f, 0.3f),
        floatArrayOf(0.84f, 0.30f, 12f, 0.8f),
        floatArrayOf(0.14f, 0.48f, 13f, 0.6f),
        floatArrayOf(0.60f, 0.78f, 20f, 0.4f),
        floatArrayOf(0.48f, 0.20f, 11f, 0.9f),
        floatArrayOf(0.70f, 0.40f, 15f, 0.15f)
    )

    private val dp = context.resources.displayMetrics.density
    private val clipPath = Path()
    private val arcRect = RectF()
    private val hudRect = RectF()

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 2400L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                phase = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        animator = null
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val cx = w * 0.5f
        val cy = h * 0.50f
        val baseR = min(w, h) * 0.27f

        // 1. Deep Ocean Water Scrim
        bgPaint.shader = RadialGradient(
            cx, cy * 0.65f, maxOf(w, h) * 0.85f,
            intArrayOf(Color.parseColor("#C20F5D82"), Color.parseColor("#D606233A"), Color.parseColor("#E6020D18")),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h, bgPaint)

        // 2. Top-Left Game Turbo Aqua Glass HUD Pill
        val pad = 20f * dp
        val hudW = min(w * 0.68f, 340f * dp)
        val hudH = 60f * dp
        hudRect.set(pad, pad + 8f * dp, pad + hudW, pad + 8f * dp + hudH)
        hudFill.shader = LinearGradient(
            hudRect.left, hudRect.top, hudRect.right, hudRect.bottom,
            Color.parseColor("#6656C8F2"), Color.parseColor("#440B2F4A"),
            Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(hudRect, 18f * dp, 18f * dp, hudFill)
        hudRim.strokeWidth = 1.2f * dp
        canvas.drawRoundRect(hudRect, 18f * dp, 18f * dp, hudRim)

        val badgeSize = 36f * dp
        val bx = hudRect.left + 12f * dp
        val by = hudRect.centerY() - badgeSize / 2f
        val badgeRect = RectF(bx, by, bx + badgeSize, by + badgeSize)
        canvas.drawRoundRect(badgeRect, 11f * dp, 11f * dp, hudFill)
        canvas.drawRoundRect(badgeRect, 11f * dp, 11f * dp, hudRim)
        hudTitlePaint.textSize = 11.5f * dp
        hudSubPaint.textSize = 10f * dp
        canvas.drawText("N", badgeRect.centerX() - 4f * dp, badgeRect.centerY() + 4f * dp, hudTitlePaint)

        val tx = badgeRect.right + 12f * dp
        canvas.drawText("NEXUS GAME PLAYER • GAME TURBO", tx, hudRect.top + 24f * dp, hudTitlePaint)
        canvas.drawCircle(tx + 4f * dp, hudRect.top + 41f * dp, 3.6f * dp, dotPaint)
        canvas.drawText("DEX READY • 0ms TOUCH ACTIVE", tx + 13f * dp, hudRect.top + 44.5f * dp, hudSubPaint)

        // 3. Expanding Water Ripple Rings
        for (i in 0..2) {
            val rp = (phase + i * 0.33f) % 1f
            val r = baseR * (0.55f + rp * 1.15f)
            ringPaint.strokeWidth = (2.5f - rp * 1.6f).coerceAtLeast(0.8f) * dp
            ringPaint.color = Color.argb(((1f - rp) * 145).toInt().coerceIn(0, 255), 88, 232, 255)
            canvas.drawCircle(cx, cy, r, ringPaint)
        }

        // 4. Center Aqua Ambient Glow
        glowPaint.shader = RadialGradient(
            cx, cy, baseR * 1.35f,
            intArrayOf(Color.parseColor("#663AE8FF"), Color.parseColor("#24159AD6"), Color.TRANSPARENT),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, baseR * 1.35f, glowPaint)

        // 5. Animated Spinning Water Vortex Swirl Arcs
        val angleDeg = phase * 360f
        canvas.save()
        canvas.rotate(angleDeg, cx, cy)
        val swirlLayers = arrayOf(
            Triple(baseR * 0.72f, 7f * dp, Color.parseColor("#D98DF5FF")),
            Triple(baseR * 0.90f, 11f * dp, Color.parseColor("#B328DAFF")),
            Triple(baseR * 1.12f, 5.5f * dp, Color.parseColor("#8C9EF4FF")),
            Triple(baseR * 1.32f, 3.5f * dp, Color.parseColor("#6645D8FF"))
        )
        swirlLayers.forEachIndexed { idx, (rad, strokeW, col) ->
            swirlPaint.strokeWidth = strokeW
            swirlPaint.color = col
            arcRect.set(cx - rad, cy - rad, cx + rad, cy + rad)
            for (k in 0..2) {
                val start = idx * 35f + k * 120f
                canvas.drawArc(arcRect, start, 68f - idx * 8f, false, swirlPaint)
            }
        }
        // Splash droplets spinning around vortex
        for (i in 0 until 16) {
            val a = (i * (360f / 16f)) * (PI / 180.0)
            val dist = baseR * (0.78f + (i % 4) * 0.16f)
            val dx = cx + (cos(a) * dist).toFloat()
            val dy = cy + (sin(a) * dist).toFloat()
            val sr = (2.5f + (i % 3) * 1.8f) * dp
            specPaint.alpha = 180
            canvas.drawCircle(dx, dy, sr, specPaint)
        }
        canvas.restore()

        // 6. Floating Translucent Water Bubbles
        droplets.forEach { d ->
            val p = (d[3] + phase) % 1f
            val bxPos = w * d[0] + sin(p * 2.0 * PI).toFloat() * 10f * dp
            val byPos = h * d[1] - p * 48f * dp
            val br = d[2] * dp * 0.65f
            drawWaterBubble(canvas, bxPos, byPos, br, 0.82f)
        }

        // 7. Center Glossy Water Bubble + Game Icon
        val centerR = baseR * 0.56f
        drawWaterBubble(canvas, cx, cy, centerR, 1f)

        val iconHalf = (centerR * 0.68f).toInt()
        if (appIcon != null) {
            canvas.save()
            clipPath.reset()
            clipPath.addRoundRect(
                RectF(cx - iconHalf, cy - iconHalf, cx + iconHalf, cy + iconHalf),
                18f * dp, 18f * dp, Path.Direction.CW
            )
            canvas.clipPath(clipPath)
            appIcon.setBounds(
                (cx - iconHalf).toInt(), (cy - iconHalf).toInt(),
                (cx + iconHalf).toInt(), (cy + iconHalf).toInt()
            )
            appIcon.draw(canvas)
            canvas.restore()
        }
        // Glossy top-left shine over icon bubble
        specPaint.alpha = 205
        canvas.drawCircle(cx - centerR * 0.36f, cy - centerR * 0.36f, centerR * 0.14f, specPaint)
        bubbleRim.strokeWidth = 2.4f * dp
        canvas.drawCircle(cx, cy, centerR, bubbleRim)

        // 8. Bottom Glowing "LAUNCHING GAME..." Text
        titlePaint.textSize = 21f * dp
        titlePaint.setShadowLayer(16f * dp, 0f, 0f, Color.parseColor("#20E3FF"))
        canvas.drawText("LAUNCHING GAME...", cx, cy + baseR * 1.48f, titlePaint)

        subPaint.textSize = 12f * dp
        canvas.drawText("$gameName  •  AQUA ENGINE READY", cx, cy + baseR * 1.48f + 22f * dp, subPaint)
    }

    private fun drawWaterBubble(canvas: Canvas, x: Float, y: Float, r: Float, alphaMult: Float) {
        bubbleFill.shader = RadialGradient(
            x - r * 0.25f, y - r * 0.25f, r * 1.15f,
            intArrayOf(
                Color.argb((45 * alphaMult).toInt(), 255, 255, 255),
                Color.argb((70 * alphaMult).toInt(), 88, 226, 255),
                Color.argb((145 * alphaMult).toInt(), 30, 180, 235)
            ),
            floatArrayOf(0f, 0.65f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(x, y, r, bubbleFill)
        bubbleRim.strokeWidth = 1.4f * dp
        bubbleRim.alpha = (210 * alphaMult).toInt()
        canvas.drawCircle(x, y, r, bubbleRim)
        specPaint.alpha = (215 * alphaMult).toInt()
        canvas.drawCircle(x - r * 0.32f, y - r * 0.32f, r * 0.20f, specPaint)
    }
}
