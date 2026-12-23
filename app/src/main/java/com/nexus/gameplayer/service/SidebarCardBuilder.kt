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
            orientation = LinearLayout.VERTICAL
            setPadding(32, 26, 32, 26)
            elevation = 20f
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#F0FFF8F0"), Color.parseColor("#EBFFFFFF"), Color.parseColor("#EBF1F6FF"))
            ).apply {
                setStroke(3, Color.parseColor("#CCFF7029"))
                cornerRadius = 56f
            }
        }

        // HarmonyOS Crystal Header
        val hdr = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(4, 0, 4, 14)
        }
        hdr.addView(TextView(ctx).apply {
            text = "N"
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#FF7029"), Color.parseColor("#FF9E57"))
            ).apply { cornerRadius = 24f }
            layoutParams = LinearLayout.LayoutParams(72, 72).apply { marginEnd = 20 }
        })
        val titleCol = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        titleCol.addView(TextView(ctx).apply {
            text = gameName
            setTextColor(Color.parseColor("#141926"))
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            maxLines = 1
        })
        titleCol.addView(TextView(ctx).apply {
            text = "NEXUS CRYSTAL OVERLAY"
            setTextColor(Color.parseColor("#FF7029"))
            textSize = 9.5f
            setTypeface(null, Typeface.BOLD)
        })
        hdr.addView(titleCol)

        hdr.addView(TextView(ctx).apply {
            text = "✕"
            setTextColor(Color.parseColor("#475569"))
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#1F64748B"))
            }
            layoutParams = LinearLayout.LayoutParams(68, 68)
            setOnClickListener { onClose() }
        })
        card.addView(hdr)

        // Divider
        card.addView(View(ctx).apply {
            setBackgroundColor(Color.parseColor("#2264748B"))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 2)
        })

        // 3x3 Frosted Glass Squircle Tool Grid (exact same actions)
        val grid = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 18, 0, 14)
        }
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
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, 8, 0, 8)
            }
            rowItems.forEach { (icon, title, action) ->
                val isPrimary = action == "Edit Keymap"
                val isExit = action == "Exit Overlay"
                val item = LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    setOnClickListener { onAction(action) }
                }
                item.addView(TextView(ctx).apply {
                    text = icon
                    textSize = 18f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(
                        when {
                            isPrimary -> Color.WHITE
                            isExit -> Color.parseColor("#EF4444")
                            else -> Color.parseColor("#1E293B")
                        }
                    )
                    gravity = Gravity.CENTER
                    background = when {
                        isPrimary -> GradientDrawable(
                            GradientDrawable.Orientation.TL_BR,
                            intArrayOf(Color.parseColor("#FF7029"), Color.parseColor("#FF9A52"))
                        ).apply { cornerRadius = 34f }
                        isExit -> GradientDrawable().apply {
                            setColor(Color.parseColor("#1FEF4444"))
                            setStroke(2, Color.parseColor("#66EF4444"))
                            cornerRadius = 34f
                        }
                        else -> GradientDrawable().apply {
                            setColor(Color.parseColor("#D9FFFFFF"))
                            setStroke(2, Color.parseColor("#3394A3B8"))
                            cornerRadius = 34f
                        }
                    }
                    layoutParams = LinearLayout.LayoutParams(104, 104)
                })
                item.addView(TextView(ctx).apply {
                    text = title
                    textSize = 10.5f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(if (isExit) Color.parseColor("#DC2626") else Color.parseColor("#334155"))
                    gravity = Gravity.CENTER
                    setPadding(0, 8, 0, 0)
                })
                row.addView(item)
            }
            grid.addView(row)
        }
        card.addView(grid)

        // Status Pill Footer
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        val usedPct = (((mi.totalMem - mi.availMem) * 100) / mi.totalMem.coerceAtLeast(1L)).toInt()
        val mode = OverlayPrefs.getPerfMode(ctx)

        val footer = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(18, 12, 18, 12)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#CCFFFFFF"))
                setStroke(2, Color.parseColor("#2694A3B8"))
                cornerRadius = 30f
            }
        }
        footer.addView(TextView(ctx).apply {
            text = "● $mode Mode"
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(if (mode == "Performance") Color.parseColor("#10B981") else Color.parseColor("#64748B"))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        footer.addView(TextView(ctx).apply {
            text = "RAM $usedPct%"
            textSize = 11f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#FF7029"))
            setPadding(16, 4, 16, 4)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1FFF7029"))
                cornerRadius = 20f
            }
        })
        card.addView(footer)
        return card
    }
}
