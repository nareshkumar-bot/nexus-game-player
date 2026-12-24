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
        val dndOn = OverlayPrefs.isDndEnabled(ctx)
        val curMode = OverlayPrefs.getPerfMode(ctx)

        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(30, 24, 30, 24)
            elevation = 20f
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                if (isFire) intArrayOf(Color.parseColor("#EB451606"), Color.parseColor("#F0240A03"), Color.parseColor("#F5120401"))
                else intArrayOf(Color.parseColor("#E60D3856"), Color.parseColor("#EC071E30"), Color.parseColor("#F004121F"))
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
            text = "N"; textSize = 16f; setTypeface(null, Typeface.BOLD); setTextColor(Color.WHITE); gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                if (isFire) intArrayOf(Color.parseColor("#FFA826"), Color.parseColor("#FF3D00"))
                else intArrayOf(Color.parseColor("#20E3FF"), Color.parseColor("#1A78FF"))
            ).apply { cornerRadius = 24f; setStroke(2, Color.parseColor("#CCF0FCFF")) }
            layoutParams = LinearLayout.LayoutParams(68, 68).apply { marginEnd = 18 }
        })
        val titleCol = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        titleCol.addView(TextView(ctx).apply {
            text = gameName; setTextColor(Color.parseColor("#F2FAFF")); textSize = 15f; setTypeface(null, Typeface.BOLD); maxLines = 1
        })
        titleCol.addView(TextView(ctx).apply {
            text = if (isFire) "NEXUS FIRE OVERLAY" else "NEXUS AQUA OVERLAY"
            setTextColor(Color.parseColor(if (isFire) "#FF9838" else "#20E3FF"))
            textSize = 9.5f; setTypeface(null, Typeface.BOLD)
        })
        hdr.addView(titleCol)

        hdr.addView(TextView(ctx).apply {
            text = "✕"; setTextColor(Color.parseColor("#B8ECFF")); textSize = 15f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor(if (isFire) "#33FF8C2B" else "#3320E3FF"))
                setStroke(2, Color.parseColor(if (isFire) "#66FF9642" else "#669CEBFF"))
            }
            layoutParams = LinearLayout.LayoutParams(66, 66)
            setOnClickListener { onClose() }
        })
        card.addView(hdr)

        card.addView(View(ctx).apply {
            setBackgroundColor(Color.parseColor(if (isFire) "#33FF8C2B" else "#3320E3FF"))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 2)
        })

        // 3x3 Grid (Exit Overlay replaced with Game-Only DND Mode!)
        val grid = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 16, 0, 12) }
        val tools = listOf(
            Triple("⌨", "Edit Keymap", "Edit Keymap"),
            Triple("⊕", "Crosshair", "Crosshair"),
            Triple("60", "FPS Monitor", "FPS Monitor"),
            Triple("🚀", "RAM Boost", "RAM Boost"),
            Triple("🎯", "Sensitivity", "Sensitivity"),
            Triple("💾", "Keymap Slots", "Keymap Slots"),
            Triple("⚙", "Settings", "Settings"),
            Triple("🔒", "Touch Lock", "Touch Lock"),
            Triple("🔕", if (dndOn) "DND: ON" else "DND Mode", "DND Mode")
        )
        tools.chunked(3).forEach { rowItems ->
            val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, 7, 0, 7) }
            rowItems.forEach { (icon, title, action) ->
                val isPrimary = action == "Edit Keymap"
                val isDndActive = action == "DND Mode" && dndOn
                val item = LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    setOnClickListener { onAction(action) }
                }
                item.addView(TextView(ctx).apply {
                    text = icon; textSize = 18f; setTypeface(null, Typeface.BOLD); setTextColor(Color.WHITE); gravity = Gravity.CENTER
                    background = when {
                        isPrimary -> GradientDrawable(
                            GradientDrawable.Orientation.TL_BR,
                            if (isFire) intArrayOf(Color.parseColor("#FFA826"), Color.parseColor("#FF3D00"))
                            else intArrayOf(Color.parseColor("#20E3FF"), Color.parseColor("#1A78FF"))
                        ).apply { cornerRadius = 34f; setStroke(2, Color.parseColor("#CCF0FCFF")) }
                        isDndActive -> GradientDrawable(
                            GradientDrawable.Orientation.TL_BR,
                            intArrayOf(Color.parseColor("#22C55E"), Color.parseColor("#0EA57A"))
                        ).apply { cornerRadius = 34f; setStroke(2, Color.parseColor("#CCF0FFF8")) }
                        else -> GradientDrawable().apply {
                            setColor(Color.parseColor(if (isFire) "#448A3010" else "#384CB8E8"))
                            setStroke(2, Color.parseColor(if (isFire) "#88FF9642" else "#708CEBFF"))
                            cornerRadius = 34f
                        }
                    }
                    layoutParams = LinearLayout.LayoutParams(100, 100)
                })
                item.addView(TextView(ctx).apply {
                    text = title; textSize = 10.5f; setTypeface(null, Typeface.BOLD)
                    setTextColor(if (isDndActive) Color.parseColor("#5AF5CE") else Color.parseColor("#D6F2FF"))
                    gravity = Gravity.CENTER; setPadding(0, 7, 0, 0)
                })
                row.addView(item)
            }
            grid.addView(row)
        }
        card.addView(grid)

        // 3 Interactive Power Modes: Battery Saver | Balanced | Performance (10s Auto RAM Cleaner)
        val modeRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 4, 0, 10)
        }
        val modes = listOf(
            Triple("🔋 Saver", "Battery Saver", "#18E6B3"),
            Triple("⚖ Balanced", "Balanced", if (isFire) "#FF9838" else "#20E3FF"),
            Triple("⚡ Perf", "Performance", "#FF4D38")
        )
        modes.forEach { (lbl, modeVal, colHex) ->
            val active = curMode == modeVal
            modeRow.addView(TextView(ctx).apply {
                text = lbl; textSize = 10.5f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                setTextColor(if (active) Color.WHITE else Color.parseColor("#B0CFE0"))
                setPadding(6, 13, 6, 13)
                background = GradientDrawable().apply {
                    setColor(Color.parseColor(if (active) colHex else if (isFire) "#384D1906" else "#380D3856"))
                    setStroke(2, Color.parseColor(if (active) "#E6FFFFFF" else if (isFire) "#66FF9642" else "#558CEBFF"))
                    cornerRadius = 24f
                }
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(5, 0, 5, 0) }
                setOnClickListener { onAction("MODE:$modeVal") }
            })
        }
        card.addView(modeRow)

        // RAM + Active Mode Footer
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        val usedPct = (((mi.totalMem - mi.availMem) * 100) / mi.totalMem.coerceAtLeast(1L)).toInt()

        val footer = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(18, 11, 18, 11)
            background = GradientDrawable().apply {
                setColor(Color.parseColor(if (isFire) "#38521B08" else "#33176087"))
                setStroke(2, Color.parseColor(if (isFire) "#66FF9642" else "#558CEBFF"))
                cornerRadius = 28f
            }
        }
        footer.addView(TextView(ctx).apply {
            text = when (curMode) {
                "Performance" -> "⚡ Perf • 10s Auto RAM Clean"
                "Battery Saver" -> "🔋 Saver • FPS & Dim Active"
                else -> "⚖ Balanced Mode"
            }
            textSize = 11f; setTypeface(null, Typeface.BOLD)
            setTextColor(
                when (curMode) {
                    "Performance" -> Color.parseColor("#FF7A59")
                    "Battery Saver" -> Color.parseColor("#18E6B3")
                    else -> Color.parseColor(if (isFire) "#FFB866" else "#9AC5DC")
                }
            )
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        footer.addView(TextView(ctx).apply {
            text = "RAM $usedPct%"; textSize = 11f; setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor(if (isFire) "#FF9838" else "#20E3FF"))
            setPadding(14, 4, 14, 4)
            background = GradientDrawable().apply {
                setColor(Color.parseColor(if (isFire) "#2EFF8C2B" else "#2E20E3FF"))
                cornerRadius = 20f
            }
        })
        card.addView(footer)
        return card
    }
}
