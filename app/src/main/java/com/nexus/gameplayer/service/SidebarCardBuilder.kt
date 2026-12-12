package com.nexus.gameplayer.service

import android.app.ActivityManager
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

object SidebarCardBuilder {
    fun build(ctx: Context, gameName: String, onAction: (String) -> Unit, onClose: () -> Unit): View {
        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL; setPadding(28, 22, 28, 22)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#EB181E29")); setStroke(3, Color.parseColor("#3485FF")); cornerRadius = 40f
            }
        }
        val hdr = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        hdr.addView(TextView(ctx).apply {
            text = gameName; setTextColor(Color.WHITE); textSize = 16f; setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        hdr.addView(TextView(ctx).apply {
            text = "✕"; setTextColor(Color.WHITE); textSize = 18f; setPadding(16, 4, 16, 4)
            setOnClickListener { onClose() }
        })
        card.addView(hdr)

        val grid = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 18, 0, 12) }
        val tools = listOf(
            Triple("⌨", "Edit Keymap", "Edit Keymap"),
            Triple("⊕", "Crosshair", "Crosshair"),
            Triple("60", "FPS Monitor", "FPS Monitor"),
            Triple("🚀", "RAM Boost", "RAM Boost"),
            Triple("⏱", "Game Timer", "Game Timer"),
            Triple("💾", "Keymap Slots", "Keymap Slots"),
            Triple("⚙", "Settings", "Settings"),
            Triple("🔒", "Touch Lock", "Touch Lock"),
            Triple("✕", "Exit Overlay", "Exit Overlay")
        )
        tools.chunked(3).forEach { rowItems ->
            val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, 8, 0, 8) }
            rowItems.forEach { (icon, title, action) ->
                val item = LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    setOnClickListener { onAction(action) }
                }
                item.addView(TextView(ctx).apply {
                    text = icon; textSize = 18f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
                    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#2A3548")) }
                    layoutParams = LinearLayout.LayoutParams(96, 96)
                })
                item.addView(TextView(ctx).apply {
                    text = title; textSize = 11f; setTextColor(Color.parseColor("#CBD5E1")); gravity = Gravity.CENTER; setPadding(0, 8, 0, 0)
                })
                row.addView(item)
            }
            grid.addView(row)
        }
        card.addView(grid)

        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        val usedPct = (((mi.totalMem - mi.availMem) * 100) / mi.totalMem.coerceAtLeast(1L)).toInt()
        val mode = OverlayPrefs.getPerfMode(ctx)

        val footer = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; setPadding(4, 10, 4, 0) }
        footer.addView(TextView(ctx).apply {
            text = "Nexus Mode: $mode"; textSize = 12f
            setTextColor(if (mode == "Performance") Color.parseColor("#22C55E") else Color.parseColor("#94A3B8"))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        footer.addView(TextView(ctx).apply {
            text = "RAM $usedPct%"; textSize = 12f; setTypeface(null, Typeface.BOLD); setTextColor(Color.parseColor("#00D2FF"))
        })
        card.addView(footer)
        return card
    }
}
