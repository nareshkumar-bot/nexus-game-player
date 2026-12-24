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
        val isFire = OverlayPrefs.isFireMode(ctx)
        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(30, 24, 30, 24)
            elevation = 20f
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                if (isFire) intArrayOf(Color.parseColor("#EB451606"), Color.parseColor("#F0240A03"), Color.parseColor("#F5120401")) else intArrayOf(Color.parseColor("#E60D3856"), Color.parseColor("#EC071E30"), Color.parseColor("#F004121F"))
            ).apply {
                setStroke(3, Color.parseColor(if (isFire) "#CCFF8C2B" else "#B320E3FF"))
                cornerRadius = 52f
            }
        }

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
                if (isFire) intArrayOf(Color.parseColor("#FFA826"), Color.parseColor("#FF3D00")) else intArrayOf(Color.parseColor(if (isFire) "#FF9838" else "#20E3FF"), Color.parseColor("#1A78FF"))
            ).apply { cornerRadius = 24f; setStroke(2, Color.parseColor("#CCF0FCFF")) }
            layoutParams = LinearLayout.LayoutParams(68, 68).apply { marginEnd = 18 }
        })
        val titleCol = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        titleCol.addView(TextView(ctx).apply {
            text = gameName
            setTextColor(Color.parseColor("#F2FAFF"))
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            maxLines = 1
        })
        titleCol.addView(TextView(ctx).apply {
            text = if (isFire) "NEXUS FIRE OVERLAY" else "NEXUS AQUA OVERLAY"
            setTextColor(Color.parseColor(if (isFire) "#FF9838" else "#20E3FF"))
            textSize = 9.5f
            setTypeface(null, Typeface.BOLD)
        })
        hdr.addView(titleCol)

        hdr.addView(TextView(ctx).apply {
            text = "✕"
            setTextColor(Color.parseColor("#B8ECFF"))
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#3320E3FF"))
                setStroke(2, Color.parseColor("#669CEBFF"))
            }
            layoutParams = LinearLayout.LayoutParams(66, 66)
            setOnClickListener { onClose() }
        })
        card.addView(hdr)

        card.addView(View(ctx).apply {
            setBackgroundColor(Color.parseColor("#3320E3FF"))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 2)
        })

        val grid = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 18, 0, 14)
        }
        val tools = listOf(
            Triple("⌨", "Edit Keymap", "Edit Keymap"),
            Triple("⊕", "Crosshair", "Crosshair"),
            Triple("60", "FPS Monitor", "FPS Monitor"),
            Triple("🚀", "RAM Boost", "RAM Boost"),
            Triple("🎯", "Sensitivity", "Sensitivity"),
            Triple("💾", "Keymap Slots", "Keymap Slots"),
            Triple("⚙", "Settings", "Settings"),
            Triple("🔒", "Touch Lock", "Touch Lock"),
            Triple("✕", "Exit Overlay", "Exit Overlay")
        )
        tools.chunked(3).forEach { rowItems ->
            val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, 8, 0, 8) }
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
                    setTextColor(if (isExit) Color.parseColor("#FF6B6B") else Color.WHITE)
                    gravity = Gravity.CENTER
                    background = when {
                        isPrimary -> GradientDrawable(
                            GradientDrawable.Orientation.TL_BR,
                            if (isFire) intArrayOf(Color.parseColor("#FFA826"), Color.parseColor("#FF3D00")) else intArrayOf(Color.parseColor(if (isFire) "#FF9838" else "#20E3FF"), Color.parseColor("#1A78FF"))
                        ).apply { cornerRadius = 34f; setStroke(2, Color.parseColor("#CCF0FCFF")) }
                        isExit -> GradientDrawable().apply {
                            setColor(Color.parseColor("#2EFF4D4D"))
                            setStroke(2, Color.parseColor("#88FF6B6B"))
                            cornerRadius = 34f
                        }
                        else -> GradientDrawable().apply {
                            setColor(Color.parseColor(if (isFire) "#448A3010" else "#384CB8E8"))
                            setStroke(2, Color.parseColor(if (isFire) "#88FF9642" else "#708CEBFF"))
                            cornerRadius = 34f
                        }
                    }
                    layoutParams = LinearLayout.LayoutParams(102, 102)
                })
                item.addView(TextView(ctx).apply {
                    text = title
                    textSize = 10.5f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(if (isExit) Color.parseColor("#FF8A8A") else Color.parseColor("#D6F2FF"))
                    gravity = Gravity.CENTER
                    setPadding(0, 8, 0, 0)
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

        val footer = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(18, 12, 18, 12)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#33176087"))
                setStroke(2, Color.parseColor("#558CEBFF"))
                cornerRadius = 30f
            }
        }
        footer.addView(TextView(ctx).apply {
            text = "● $mode Mode"
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(if (mode == "Performance") Color.parseColor("#18E6B3") else Color.parseColor("#9AC5DC"))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        footer.addView(TextView(ctx).apply {
            text = "RAM $usedPct%"
            textSize = 11f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor(if (isFire) "#FF9838" else "#20E3FF"))
            setPadding(16, 4, 16, 4)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#2E20E3FF"))
                cornerRadius = 20f
            }
        })
        card.addView(footer)
        return card
    }
}
