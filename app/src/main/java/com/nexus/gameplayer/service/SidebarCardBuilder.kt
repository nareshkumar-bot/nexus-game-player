package com.nexus.gameplayer.service

import android.app.ActivityManager
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.*
import android.widget.*

object SidebarCardBuilder {
    fun build(
        ctx: Context,
        gameName: String,
        onAction: (String) -> Unit,
        onClose: () -> Unit
    ): View {
        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 28, 32, 24)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#EB181E29"))
                setStroke(3, Color.parseColor("#3485FF"))
                cornerRadius = 46f
            }
        }

        // Header: Game Name + Close
        val header = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = TextView(ctx).apply {
            text = gameName
            setTextColor(Color.WHITE)
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val closeBtn = TextView(ctx).apply {
            text = "✕"
            setTextColor(Color.parseColor("#AAB4C3"))
            textSize = 18f
            setPadding(16, 4, 8, 4)
            setOnClickListener { onClose() }
        }
        header.addView(title)
        header.addView(closeBtn)
        card.addView(header)

        // Pill Tabs: Keymap | Tools
        val tabBar = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 20, 0, 18)
        }
        val gridHolder = FrameLayout(ctx)

        fun tabStyle(active: Boolean) = GradientDrawable().apply {
            setColor(if (active) Color.parseColor("#303A49") else Color.TRANSPARENT)
            cornerRadius = 40f
        }

        val tabKeymap = TextView(ctx).apply {
            text = "Keymap"
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            textSize = 13f
            setPadding(0, 14, 0, 14)
            background = tabStyle(true)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val tabTools = TextView(ctx).apply {
            text = "Tools"
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#AAB4C3"))
            textSize = 13f
            setPadding(0, 14, 0, 14)
            background = tabStyle(false)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        fun buildGrid(items: List<Pair<String, String>>): LinearLayout {
            val col = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
            items.chunked(3).forEach { rowItems ->
                val row = LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    setPadding(0, 10, 0, 14)
                }
                rowItems.forEach { (icon, label) ->
                    val cell = LinearLayout(ctx).apply {
                        orientation = LinearLayout.VERTICAL
                        gravity = Gravity.CENTER_HORIZONTAL
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                        setOnClickListener { onAction(label) }
                    }
                    val circle = TextView(ctx).apply {
                        text = icon
                        gravity = Gravity.CENTER
                        setTextColor(Color.WHITE)
                        textSize = 18f
                        background = GradientDrawable().apply {
                            shape = GradientDrawable.OVAL
                            setColor(Color.parseColor("#303A49"))
                        }
                        layoutParams = LinearLayout.LayoutParams(108, 108)
                    }
                    val txt = TextView(ctx).apply {
                        text = label
                        gravity = Gravity.CENTER
                        setTextColor(Color.parseColor("#E2E8F0"))
                        textSize = 11f
                        setPadding(4, 8, 4, 0)
                    }
                    cell.addView(circle)
                    cell.addView(txt)
                    row.addView(cell)
                }
                col.addView(row)
            }
            return col
        }

        val keymapGrid = buildGrid(listOf(
            "⌨" to "Edit Keymap", "⊕" to "Crosshair", "↓" to "Recoil",
            "⚡" to "Macro", "60" to "FPS Monitor", "✖" to "Exit Overlay"
        ))
        val toolsGrid = buildGrid(listOf(
            "⊘" to "DND Mode", "🚀" to "RAM Boost", "🔒" to "Touch Lock",
            "⛶" to "Stretch", "⏱" to "Game Timer", "⚙" to "Touch Fix"
        ))

        gridHolder.addView(keymapGrid)
        tabKeymap.setOnClickListener {
            tabKeymap.background = tabStyle(true); tabKeymap.setTextColor(Color.WHITE)
            tabTools.background = tabStyle(false); tabTools.setTextColor(Color.parseColor("#AAB4C3"))
            gridHolder.removeAllViews(); gridHolder.addView(keymapGrid)
        }
        tabTools.setOnClickListener {
            tabTools.background = tabStyle(true); tabTools.setTextColor(Color.WHITE)
            tabKeymap.background = tabStyle(false); tabKeymap.setTextColor(Color.parseColor("#AAB4C3"))
            gridHolder.removeAllViews(); gridHolder.addView(toolsGrid)
        }

        tabBar.addView(tabKeymap)
        tabBar.addView(tabTools)
        card.addView(tabBar)
        card.addView(gridHolder)

        // Footer: Live RAM %
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        val usedPct = (((mi.totalMem - mi.availMem) * 100) / mi.totalMem.coerceAtLeast(1)).toInt()

        val footer = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(4, 16, 4, 0)
        }
        val optTxt = TextView(ctx).apply {
            text = "Nexus Mode: Balanced"
            setTextColor(Color.parseColor("#AAB4C3"))
            textSize = 11f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val ramTxt = TextView(ctx).apply {
            text = "RAM $usedPct%"
            setTextColor(Color.parseColor("#00D2FF"))
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
        }
        footer.addView(optTxt)
        footer.addView(ramTxt)
        card.addView(footer)

        return card
    }
}
