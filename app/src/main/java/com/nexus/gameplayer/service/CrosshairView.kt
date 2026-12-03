package com.nexus.gameplayer.service

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View

class CrosshairView(
    ctx: Context,
    var styleIndex: Int = 0,
    var crosshairColor: Int = Color.parseColor("#00D2FF")
) : View(ctx) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeWidth = 4.5f
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        paint.color = crosshairColor
        dotPaint.color = crosshairColor
        val cx = width / 2f
        val cy = height / 2f
        val r = width * 0.32f

        when (styleIndex) {
            0 -> { // Classic Plus with gap
                val g = 8f
                canvas.drawLine(cx - r, cy, cx - g, cy, paint)
                canvas.drawLine(cx + g, cy, cx + r, cy, paint)
                canvas.drawLine(cx, cy - r, cx, cy - g, paint)
                canvas.drawLine(cx, cy + g, cx, cy + r, paint)
            }
            1 -> { // Dot + Thin Cross
                canvas.drawCircle(cx, cy, 4f, dotPaint)
                canvas.drawLine(cx - r, cy, cx - 10f, cy, paint)
                canvas.drawLine(cx + 10f, cy, cx + r, cy, paint)
                canvas.drawLine(cx, cy - r, cx, cy - 10f, paint)
                canvas.drawLine(cx, cy + 10f, cx, cy + r, paint)
            }
            2 -> { // Circle + 4 Ticks
                canvas.drawCircle(cx, cy, r * 0.7f, paint)
                canvas.drawLine(cx - r, cy, cx - r * 0.55f, cy, paint)
                canvas.drawLine(cx + r * 0.55f, cy, cx + r, cy, paint)
                canvas.drawLine(cx, cy - r, cx, cy - r * 0.55f, paint)
                canvas.drawLine(cx, cy + r * 0.55f, cx, cy + r, paint)
            }
            3 -> { // Circle + X
                canvas.drawCircle(cx, cy, r * 0.75f, paint)
                val d = r * 0.35f
                canvas.drawLine(cx - d, cy - d, cx + d, cy + d, paint)
                canvas.drawLine(cx + d, cy - d, cx - d, cy + d, paint)
            }
            4 -> { // Tactical Double Ring
                canvas.drawCircle(cx, cy, r * 0.85f, paint)
                canvas.drawCircle(cx, cy, r * 0.42f, paint)
                canvas.drawCircle(cx, cy, 4f, dotPaint)
                canvas.drawLine(cx - r, cy, cx - r * 0.5f, cy, paint)
                canvas.drawLine(cx + r * 0.5f, cy, cx + r, cy, paint)
                canvas.drawLine(cx, cy - r, cx, cy - r * 0.5f, paint)
                canvas.drawLine(cx, cy + r * 0.5f, cx, cy + r, paint)
            }
            5 -> { // T-Shape FPS
                val g = 8f
                canvas.drawLine(cx - r, cy, cx - g, cy, paint)
                canvas.drawLine(cx + g, cy, cx + r, cy, paint)
                canvas.drawLine(cx, cy + g, cx, cy + r, paint)
                canvas.drawCircle(cx, cy, 3.5f, dotPaint)
            }
            6 -> { // Inward Brackets + Dot
                canvas.drawCircle(cx, cy, 4.5f, dotPaint)
                canvas.drawCircle(cx, cy, r * 0.8f, paint)
                canvas.drawLine(cx - r * 0.7f, cy, cx - 12f, cy, paint)
                canvas.drawLine(cx + 12f, cy, cx + r * 0.7f, cy, paint)
            }
            else -> { // Simple Red/Cyan Dot
                canvas.drawCircle(cx, cy, 7f, dotPaint)
            }
        }
    }
}
