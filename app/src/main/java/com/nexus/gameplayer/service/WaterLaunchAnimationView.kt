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
    private val appIcon: Drawable?,
    private val isFire: Boolean = false
) : View(context) {

    private var phase = 0f
    private var animator: ValueAnimator? = null
    private val dp = context.resources.displayMetrics.density

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val swirlPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val orbFill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val orbRim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val specPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val hudFill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val hudRim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
        letterSpacing = 0.11f
    }
    private val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val hudTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val hudSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#18E6B3") }

    private val droplets = listOf(
        floatArrayOf(0.18f, 0.72f, 22f, 0.10f),
        floatArrayOf(0.28f, 0.34f, 15f, 0.50f),
        floatArrayOf(0.66f, 0.24f, 26f, 0.20f),
        floatArrayOf(0.76f, 0.62f, 17f, 0.70f),
        floatArrayOf(0.35f, 0.80f, 13f, 0.30f),
        floatArrayOf(0.84f, 0.30f, 12f, 0.80f),
        floatArrayOf(0.14f, 0.48f, 13f, 0.60f),
        floatArrayOf(0.60f, 0.78f, 19f, 0.40f),
        floatArrayOf(0.48f, 0.20f, 11f, 0.90f),
        floatArrayOf(0.70f, 0.40f, 15f, 0.15f)
    )

    private val clipPath = Path()
    private val arcRect = RectF()
    private val hudRect = RectF()

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = if (isFire) 1800L else 2200L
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
        animator?.cancel(); animator = null
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val cx = w * 0.5f
        val cy = h * 0.5f
        val baseR = min(w, h) * 0.28f

        // 1. Fullscreen Backdrop Scrim
        bgPaint.shader = RadialGradient(
            cx, cy, maxOf(w, h) * 0.85f,
            if (isFire) intArrayOf(Color.parseColor("#BF5C1E06"), Color.parseColor("#D9240903"), Color.parseColor("#EB0A0301"))
            else intArrayOf(Color.parseColor("#BF0E5E84"), Color.parseColor("#D606233A"), Color.parseColor("#E6020D18")),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h, bgPaint)

        // 2. Top-Left Game Turbo Pill
        val pad = 18f * dp
        val hudW = min(w * 0.68f, 340f * dp)
        val hudH = 58f * dp
        hudRect.set(pad, pad + 10f * dp, pad + hudW, pad + 10f * dp + hudH)
        hudFill.shader = LinearGradient(
            hudRect.left, hudRect.top, hudRect.right, hudRect.bottom,
            if (isFire) Color.parseColor("#77A83C10") else Color.parseColor("#6656C8F2"),
            if (isFire) Color.parseColor("#55240802") else Color.parseColor("#440B2F4A"),
            Shader.TileMode.CLAMP
        )
        hudRim.color = if (isFire) Color.parseColor("#AAFF9E42") else Color.parseColor("#998CEBFF")
        hudRim.strokeWidth = 1.2f * dp
        canvas.drawRoundRect(hudRect, 18f * dp, 18f * dp, hudFill)
        canvas.drawRoundRect(hudRect, 18f * dp, 18f * dp, hudRim)

        val badgeSize = 34f * dp
        val bx = hudRect.left + 12f * dp
        val by = hudRect.centerY() - badgeSize / 2f
        val badgeRect = RectF(bx, by, bx + badgeSize, by + badgeSize)
        canvas.drawRoundRect(badgeRect, 11f * dp, 11f * dp, hudFill)
        canvas.drawRoundRect(badgeRect, 11f * dp, 11f * dp, hudRim)
        hudTitlePaint.textSize = 11.5f * dp
        hudSubPaint.textSize = 10f * dp
        hudSubPaint.color = if (isFire) Color.parseColor("#FFC95C") else Color.parseColor("#5AF5CE")
        canvas.drawText("N", badgeRect.centerX() - 4f * dp, badgeRect.centerY() + 4f * dp, hudTitlePaint)

        val tx = badgeRect.right + 12f * dp
        canvas.drawText("NEXUS GAME PLAYER • GAME TURBO", tx, hudRect.top + 23f * dp, hudTitlePaint)
        canvas.drawCircle(tx + 4f * dp, hudRect.top + 40f * dp, 3.6f * dp, dotPaint)
        canvas.drawText(
            if (isFire) "FIRE TURBO • 0ms TOUCH READY" else "DEX READY • 0ms TOUCH ACTIVE",
            tx + 13f * dp, hudRect.top + 43.5f * dp, hudSubPaint
        )

        // 3. Expanding Pulse Rings from exact center
        for (i in 0..2) {
            val rp = (phase + i * 0.33f) % 1f
            val r = baseR * (0.55f + rp * 1.18f)
            ringPaint.strokeWidth = (2.6f - rp * 1.7f).coerceAtLeast(0.8f) * dp
            val alpha = ((1f - rp) * 155).toInt().coerceIn(0, 255)
            ringPaint.color = if (isFire) Color.argb(alpha, 255, 138, 36) else Color.argb(alpha, 88, 232, 255)
            canvas.drawCircle(cx, cy, r, ringPaint)
        }

        // 4. Center Glow Aura
        glowPaint.shader = RadialGradient(
            cx, cy, baseR * 1.45f,
            if (isFire) intArrayOf(Color.parseColor("#77FF7A14"), Color.parseColor("#2EFF3300"), Color.TRANSPARENT)
            else intArrayOf(Color.parseColor("#663AE8FF"), Color.parseColor("#24159AD6"), Color.TRANSPARENT),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, baseR * 1.45f, glowPaint)

        // 5. Dual-Direction Swirling Vortex (Outer + Inner Currents)
        val angleDeg = phase * 360f
        canvas.save()
        canvas.rotate(angleDeg, cx, cy)
        val swirls = if (isFire) arrayOf(
            Triple(baseR * 0.68f, 9f * dp, Color.parseColor("#E6FFD15C")),
            Triple(baseR * 0.86f, 13f * dp, Color.parseColor("#CCFF6B00")),
            Triple(baseR * 1.06f, 7f * dp, Color.parseColor("#B3FF3D00")),
            Triple(baseR * 1.26f, 4.5f * dp, Color.parseColor("#88FFB03B"))
        ) else arrayOf(
            Triple(baseR * 0.68f, 8f * dp, Color.parseColor("#E6D4FBFF")),
            Triple(baseR * 0.86f, 13f * dp, Color.parseColor("#CC2CE8FF")),
            Triple(baseR * 1.06f, 7f * dp, Color.parseColor("#A67BEBFF")),
            Triple(baseR * 1.26f, 4.5f * dp, Color.parseColor("#8016A3E6"))
        )
        swirls.forEachIndexed { idx, (rad, strokeW, col) ->
            swirlPaint.strokeWidth = strokeW
            swirlPaint.color = col
            arcRect.set(cx - rad, cy - rad, cx + rad, cy + rad)
            for (k in 0..3) {
                val start = idx * 28f + k * 90f
                canvas.drawArc(arcRect, start, 56f - idx * 5f, false, swirlPaint)
            }
        }
        // Spinning water spray droplets / fire sparks
        for (i in 0 until 22) {
            val a = (i * (360f / 22f)) * (PI / 180.0)
            val dist = baseR * (0.72f + (i % 5) * 0.14f)
            val dx = cx + (cos(a) * dist).toFloat()
            val dy = cy + (sin(a) * dist).toFloat()
            val sr = (2.2f + (i % 3) * 1.8f) * dp
            specPaint.color = if (isFire) Color.parseColor("#FFE58F") else Color.WHITE
            specPaint.alpha = 200
            canvas.drawCircle(dx, dy, sr, specPaint)
        }
        canvas.restore()

        // Counter-rotating fine mist / flame swirl for organic vortex depth
        canvas.save()
        canvas.rotate(-angleDeg * 0.65f, cx, cy)
        swirlPaint.strokeWidth = 3.2f * dp
        swirlPaint.color = if (isFire) Color.parseColor("#88FF9E2C") else Color.parseColor("#88B8F6FF")
        val mr = baseR * 0.96f
        arcRect.set(cx - mr, cy - mr, cx + mr, cy + mr)
        for (k in 0..2) canvas.drawArc(arcRect, k * 120f + 20f, 52f, false, swirlPaint)
        canvas.restore()

        // 6. Floating Bubbles (Water) or Rising Glowing Embers (Fire)
        droplets.forEach { d ->
            val p = (d[3] + phase) % 1f
            val px = w * d[0] + sin(p * 2.0 * PI).toFloat() * 10f * dp
            val py = h * d[1] - p * 54f * dp
            val pr = d[2] * dp * 0.62f
            drawOrb(canvas, px, py, pr, 0.85f)
        }

        // 7. Center Glossy Orb + Game Icon
        val centerR = baseR * 0.54f
        drawOrb(canvas, cx, cy, centerR, 1f)

        val iconHalf = (centerR * 0.68f).toInt()
        if (appIcon != null) {
            canvas.save()
            clipPath.reset()
            clipPath.addRoundRect(
                RectF(cx - iconHalf, cy - iconHalf, cx + iconHalf, cy + iconHalf),
                18f * dp, 18f * dp, Path.Direction.CW
            )
            canvas.clipPath(clipPath)
            appIcon.setBounds((cx - iconHalf).toInt(), (cy - iconHalf).toInt(), (cx + iconHalf).toInt(), (cy + iconHalf).toInt())
            appIcon.draw(canvas)
            canvas.restore()
        }
        specPaint.color = Color.WHITE
        specPaint.alpha = 210
        canvas.drawCircle(cx - centerR * 0.35f, cy - centerR * 0.35f, centerR * 0.13f, specPaint)
        orbRim.strokeWidth = 2.6f * dp
        orbRim.color = if (isFire) Color.parseColor("#E6FFD57A") else Color.parseColor("#E6D8FAFF")
        canvas.drawCircle(cx, cy, centerR, orbRim)

        // 8. Centered "LAUNCHING GAME..." Text
        titlePaint.textSize = 21f * dp
        titlePaint.color = if (isFire) Color.parseColor("#FFC145") else Color.parseColor("#5EF0FF")
        titlePaint.setShadowLayer(16f * dp, 0f, 0f, if (isFire) Color.parseColor("#FF4D00") else Color.parseColor("#20E3FF"))
        canvas.drawText("LAUNCHING GAME...", cx, cy + baseR * 1.48f, titlePaint)

        subPaint.textSize = 12f * dp
        subPaint.color = if (isFire) Color.parseColor("#FFE4C7") else Color.parseColor("#D8F5FF")
        canvas.drawText(
            if (isFire) "$gameName  •  FIRE ENGINE READY" else "$gameName  •  AQUA ENGINE READY",
            cx, cy + baseR * 1.48f + 22f * dp, subPaint
        )
    }

    private fun drawOrb(canvas: Canvas, x: Float, y: Float, r: Float, alphaMult: Float) {
        if (!isFire) {
            orbFill.shader = RadialGradient(
                x - r * 0.25f, y - r * 0.25f, r * 1.15f,
                intArrayOf(
                    Color.argb((45 * alphaMult).toInt(), 255, 255, 255),
                    Color.argb((75 * alphaMult).toInt(), 88, 226, 255),
                    Color.argb((150 * alphaMult).toInt(), 30, 180, 235)
                ),
                floatArrayOf(0f, 0.65f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(x, y, r, orbFill)
            orbRim.strokeWidth = 1.4f * dp
            orbRim.color = Color.argb((210 * alphaMult).toInt(), 220, 250, 255)
            canvas.drawCircle(x, y, r, orbRim)
            specPaint.color = Color.WHITE
            specPaint.alpha = (215 * alphaMult).toInt()
            canvas.drawCircle(x - r * 0.32f, y - r * 0.32f, r * 0.20f, specPaint)
        } else {
            orbFill.shader = RadialGradient(
                x, y, r * 1.15f,
                intArrayOf(
                    Color.argb((190 * alphaMult).toInt(), 255, 230, 130),
                    Color.argb((140 * alphaMult).toInt(), 255, 115, 20),
                    Color.argb((90 * alphaMult).toInt(), 210, 35, 0)
                ),
                floatArrayOf(0f, 0.58f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(x, y, r, orbFill)
            orbRim.strokeWidth = 1.5f * dp
            orbRim.color = Color.argb((200 * alphaMult).toInt(), 255, 205, 100)
            canvas.drawCircle(x, y, r, orbRim)
        }
    }
}
