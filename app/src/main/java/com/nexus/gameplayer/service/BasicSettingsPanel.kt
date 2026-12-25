package com.nexus.gameplayer.service

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.*

object BasicSettingsPanel {
    fun build(ctx: Context, onChanged: () -> Unit, onClose: () -> Unit): View {
        val prefs = ctx.getSharedPreferences("nexus_settings", Context.MODE_PRIVATE)
        val isFire = OverlayPrefs.isFireMode(ctx)
        val accentHex = if (isFire) "#FF8C2B" else "#20E3FF"
        val deepHex = if (isFire) "#FF4D00" else "#1A78FF"
        val chipHex = if (isFire) "#554D1906" else "#550D3856"
        val rimHex = if (isFire) "#CCFF9642" else "#B320E3FF"

        val root = FrameLayout(ctx).apply { setBackgroundColor(Color.parseColor("#88000000")) }
        val panel = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(34, 24, 34, 24)
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                if (isFire) intArrayOf(Color.parseColor("#EB451606"), Color.parseColor("#F0240A03"), Color.parseColor("#F5120401"))
                else intArrayOf(Color.parseColor("#E60D3856"), Color.parseColor("#EC071E30"), Color.parseColor("#F004121F"))
            ).apply {
                setStroke(3, Color.parseColor(rimHex))
                cornerRadius = 36f
            }
        }

        panel.addView(TextView(ctx).apply {
            text = "NEXUS ENGINE SETTINGS"
            setTextColor(Color.parseColor(accentHex))
            textSize = 15f; setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER; setPadding(0, 0, 0, 12)
        })

        val scroll = ScrollView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val body = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(body)

        fun addSection(label: String) {
            body.addView(TextView(ctx).apply {
                text = label; setTextColor(Color.parseColor(accentHex))
                textSize = 11f; setTypeface(null, Typeface.BOLD); setPadding(0, 14, 0, 6)
            })
        }

        fun addToggle(label: String, key: String, def: Boolean, onToggle: (Boolean) -> Unit = {}) {
            val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, 5, 0, 7) }
            row.addView(TextView(ctx).apply {
                text = label; setTextColor(Color.WHITE); textSize = 13f
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            row.addView(Switch(ctx).apply {
                isChecked = prefs.getBoolean(key, def)
                setOnCheckedChangeListener { _, chk ->
                    prefs.edit().putBoolean(key, chk).apply()
                    onToggle(chk); onChanged()
                }
            })
            body.addView(row)
        }

        fun addSlider(label: String, min: Int, max: Int, cur: Int, suffix: String, onSet: (Int) -> Unit) {
            val tv = TextView(ctx).apply { text = "$label: $cur$suffix"; setTextColor(Color.WHITE); textSize = 12.5f; setPadding(0, 6, 0, 2) }
            body.addView(tv)
            body.addView(SeekBar(ctx).apply {
                this.max = max - min
                progress = (cur - min).coerceIn(0, max - min)
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                        val v = p + min; tv.text = "$label: $v$suffix"; onSet(v); onChanged()
                    }
                    override fun onStartTrackingTouch(s: SeekBar?) {}
                    override fun onStopTrackingTouch(s: SeekBar?) {}
                })
            })
        }

        fun addChipRow(label: String, options: List<Pair<String, Int>>, current: Int, onPick: (Int) -> Unit) {
            body.addView(TextView(ctx).apply { text = label; setTextColor(Color.WHITE); textSize = 12.5f; setPadding(0, 8, 0, 6) })
            val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
            val btns = mutableListOf<Pair<TextView, Int>>()
            fun refresh(sel: Int) {
                btns.forEach { (b, v) ->
                    b.background = GradientDrawable().apply {
                        setColor(Color.parseColor(if (v == sel) deepHex else chipHex))
                        setStroke(2, Color.parseColor(if (v == sel) accentHex else "#44FFFFFF"))
                        cornerRadius = 18f
                    }
                }
            }
            options.forEach { (txt, v) ->
                val b = TextView(ctx).apply {
                    text = txt; setTextColor(Color.WHITE); textSize = 11f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER; setPadding(8, 12, 8, 12)
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(4, 0, 4, 0) }
                    setOnClickListener { onPick(v); refresh(v); onChanged() }
                }
                btns.add(b to v); row.addView(b)
            }
            refresh(current)
            body.addView(row)
        }

        // 1. BASIC & CURSOR
        addSection("BASIC & CURSOR")
        addToggle("Show Touch Point", "show_touch", false)
        addSlider("Keymap Transparency", 0, 100, prefs.getInt("keymap_alpha", 0), "%") { prefs.edit().putInt("keymap_alpha", it).apply() }
        addSlider("Mouse Pointer Speed", 10, 300, prefs.getInt("mouse_pointer_speed", 100), "%") { prefs.edit().putInt("mouse_pointer_speed", it).apply() }
        addSlider("Cursor Size", 16, 42, prefs.getInt("cursor_size", 24), "px") { prefs.edit().putInt("cursor_size", it).apply() }
        addChipRow(
            "Cursor Color",
            listOf("Theme" to 0, "Green" to 1, "Red" to 2, "White" to 3),
            prefs.getInt("cursor_style", 0)
        ) { prefs.edit().putInt("cursor_style", it).apply() }

        // 2. TOUCH LOCK ENGINE (AUTO BRIGHTNESS + REAL FPS LIMIT)
        addSection("TOUCH LOCK (AUTO-DIM & REAL FPS ENGINE)")
        addSlider("Auto-Dim Brightness", 1, 60, OverlayPrefs.getLockDim(ctx), "%") { OverlayPrefs.setLockDim(ctx, it) }
        addChipRow(
            "Touch Lock Game FPS Limit (Battery Save)",
            listOf("OFF" to 0, "15 FPS" to 15, "20 FPS" to 20, "30 FPS" to 30),
            OverlayPrefs.getLockFps(ctx)
        ) { OverlayPrefs.setLockFps(ctx, it) }

        // 3. BATTERY SAVER SETTINGS
        addSection("BATTERY SAVER MODE SETTINGS")
        addSlider("Battery Saver Screen Dim", 0, 70, OverlayPrefs.getBatteryDim(ctx), "%") { OverlayPrefs.setBatteryDim(ctx, it) }
        addChipRow(
            "Battery Saver Game FPS Cap",
            listOf("OFF" to 0, "30 FPS" to 30, "45 FPS" to 45, "60 FPS" to 60),
            OverlayPrefs.getBatteryFps(ctx)
        ) { OverlayPrefs.setBatteryFps(ctx, it) }

        // 4. FLOATING EDGE BAR POSITION
        addSection("FLOATING ICON POSITION")
        val curEdge = OverlayPrefs.getEdge(ctx)
        val edgeRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        val edgeBtns = mutableListOf<Pair<TextView, String>>()
        fun refreshEdge(sel: String) {
            edgeBtns.forEach { (b, v) ->
                b.background = GradientDrawable().apply {
                    setColor(Color.parseColor(if (v == sel) deepHex else chipHex))
                    cornerRadius = 16f
                }
            }
        }
        listOf("LEFT", "RIGHT", "TOP", "BOTTOM").forEach { ed ->
            val b = TextView(ctx).apply {
                text = ed; setTextColor(Color.WHITE); textSize = 11f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER; setPadding(6, 12, 6, 12)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(4, 0, 4, 0) }
                setOnClickListener { OverlayPrefs.setEdge(ctx, ed); refreshEdge(ed); onChanged() }
            }
            edgeBtns.add(b to ed); edgeRow.addView(b)
        }
        refreshEdge(curEdge)
        body.addView(edgeRow)

        panel.addView(scroll)

        val done = TextView(ctx).apply {
            text = "SAVE & CLOSE"; setTextColor(Color.WHITE); textSize = 13f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            setPadding(0, 18, 0, 18)
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor(accentHex), Color.parseColor(deepHex))
            ).apply { cornerRadius = 22f }
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = 14 }
            setOnClickListener { onChanged(); onClose() }
        }
        panel.addView(done)

        val maxH = (ctx.resources.displayMetrics.heightPixels * 0.86f).toInt()
        val cardW = (ctx.resources.displayMetrics.widthPixels * 0.82f).toInt().coerceIn(640, 840)
        root.addView(panel, FrameLayout.LayoutParams(cardW, maxH, Gravity.CENTER))
        return root
    }
}
