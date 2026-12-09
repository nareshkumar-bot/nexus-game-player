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
        val root = FrameLayout(ctx).apply { setBackgroundColor(Color.parseColor("#88000000")) }

        val panel = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 26, 36, 24)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#F5111827"))
                setStroke(3, Color.parseColor("#00D2FF"))
                cornerRadius = 32f
            }
        }

        panel.addView(TextView(ctx).apply {
            text = "NEXUS ENGINE SETTINGS"
            setTextColor(Color.parseColor("#00D2FF"))
            textSize = 15f; setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER; setPadding(0, 0, 0, 14)
        })

        val scroll = ScrollView(ctx)
        val body = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(body)

        fun addSection(label: String) {
            body.addView(TextView(ctx).apply {
                text = label; setTextColor(Color.parseColor("#64748B"))
                textSize = 11f; setTypeface(null, Typeface.BOLD); setPadding(0, 14, 0, 6)
            })
        }

        fun addToggle(label: String, key: String, def: Boolean) {
            val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, 6, 0, 8) }
            row.addView(TextView(ctx).apply {
                text = label; setTextColor(Color.WHITE); textSize = 13f
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            row.addView(Switch(ctx).apply {
                isChecked = prefs.getBoolean(key, def)
                setOnCheckedChangeListener { _, chk -> prefs.edit().putBoolean(key, chk).apply(); onChanged() }
            })
            body.addView(row)
        }

        fun addSlider(label: String, min: Int, max: Int, cur: Int, suffix: String, onSet: (Int) -> Unit) {
            val tv = TextView(ctx).apply { text = "$label: $cur$suffix"; setTextColor(Color.WHITE); textSize = 13f; setPadding(0, 8, 0, 2) }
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

        // 1. BASIC
        addSection("BASIC")
        addToggle("Show Touch Point", "show_touch", false)
        addSlider("Keymap Transparency", 10, 100, prefs.getInt("keymap_alpha", 80), "%") {
            prefs.edit().putInt("keymap_alpha", it).apply()
        }

        // 2. ULTRA SMOOTH AIM (4 Pro Controls + ON/OFF)
        addSection("ULTRA SMOOTH AIM (JITTER-FREE)")
        addToggle("Ultra Smooth Engine", "ultra_smooth", true)
        addSlider("Smoothness Level", 10, 85, prefs.getInt("aim_smooth", 40), "%") {
            prefs.edit().putInt("aim_smooth", it).apply()
        }
        addSlider("Deadzone (Anti-Drift)", 0, 6, prefs.getInt("aim_deadzone", 2), "px") {
            prefs.edit().putInt("aim_deadzone", it).apply()
        }
        val curBoost = (prefs.getFloat("cam_boost", 1.2f) * 10).toInt()
        addSlider("Camera Boost", 5, 30, curBoost, "x") {
            prefs.edit().putFloat("cam_boost", it / 10f).apply()
        }

        body.addView(TextView(ctx).apply { text = "Aim Response Curve"; setTextColor(Color.WHITE); textSize = 13f; setPadding(0, 10, 0, 6) })
        val curveRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        val curves = listOf("Linear" to 0, "Precision" to 1, "Fast Flick" to 2)
        val curCurve = prefs.getInt("aim_curve", 1)
        val curveBtns = mutableListOf<Pair<TextView, Int>>()
        fun refreshCurve(sel: Int) {
            curveBtns.forEach { (b, v) ->
                b.background = GradientDrawable().apply { setColor(Color.parseColor(if (v == sel) "#00D2FF" else "#1E293B")); cornerRadius = 14f }
                b.setTextColor(if (v == sel) Color.BLACK else Color.WHITE)
            }
        }
        curves.forEach { (name, idx) ->
            val b = TextView(ctx).apply {
                text = name; textSize = 11f; gravity = Gravity.CENTER; setPadding(10, 14, 10, 14)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(4, 0, 4, 0) }
                setOnClickListener { prefs.edit().putInt("aim_curve", idx).apply(); refreshCurve(idx); onChanged() }
            }
            curveBtns.add(b to idx); curveRow.addView(b)
        }
        refreshCurve(curCurve)
        body.addView(curveRow)

        // 3. MOUSE SETTINGS
        addSection("MOUSE CURSOR")
        val curSens = (prefs.getFloat("mouse_sens", 1.5f) * 10).toInt()
        addSlider("Cursor Sensitivity", 5, 50, curSens, "") {
            prefs.edit().putFloat("mouse_sens", it / 10f).apply()
        }
        addSlider("Cursor Size", 14, 42, prefs.getInt("cursor_size", 24), "dp") {
            prefs.edit().putInt("cursor_size", it).apply()
        }

        body.addView(TextView(ctx).apply { text = "Cursor Color"; setTextColor(Color.WHITE); textSize = 13f; setPadding(0, 10, 0, 6) })
        val styleRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        val styles = listOf("Cyan" to 0, "Green" to 1, "Red" to 2, "White" to 3)
        val curStyle = prefs.getInt("cursor_style", 0)
        val styleBtns = mutableListOf<Pair<TextView, Int>>()
        fun refreshStyle(sel: Int) {
            styleBtns.forEach { (b, v) ->
                b.background = GradientDrawable().apply { setColor(Color.parseColor(if (v == sel) "#00D2FF" else "#1E293B")); cornerRadius = 14f }
                b.setTextColor(if (v == sel) Color.BLACK else Color.WHITE)
            }
        }
        styles.forEach { (name, idx) ->
            val b = TextView(ctx).apply {
                text = name; textSize = 11f; gravity = Gravity.CENTER; setPadding(10, 14, 10, 14)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(4, 0, 4, 0) }
                setOnClickListener { prefs.edit().putInt("cursor_style", idx).apply(); refreshStyle(idx); onChanged() }
            }
            styleBtns.add(b to idx); styleRow.addView(b)
        }
        refreshStyle(curStyle)
        body.addView(styleRow)

        panel.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

        // Bottom SAVE + CLOSE Row
        val btnRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = 14 }
        }
        val closeBtn = TextView(ctx).apply {
            text = "CLOSE"; setTextColor(Color.WHITE); textSize = 13f; setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER; setPadding(0, 16, 0, 16)
            background = GradientDrawable().apply { setColor(Color.parseColor("#334155")); cornerRadius = 18f }
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = 8 }
            setOnClickListener { onClose() }
        }
        val saveBtn = TextView(ctx).apply {
            text = "SAVE"; setTextColor(Color.BLACK); textSize = 13f; setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER; setPadding(0, 16, 0, 16)
            background = GradientDrawable().apply { setColor(Color.parseColor("#00D2FF")); cornerRadius = 18f }
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = 8 }
            setOnClickListener {
                onChanged()
                Toast.makeText(ctx, "Settings Saved!", Toast.LENGTH_SHORT).show()
                onClose()
            }
        }
        btnRow.addView(closeBtn); btnRow.addView(saveBtn)
        panel.addView(btnRow)

        root.addView(panel, FrameLayout.LayoutParams(780, FrameLayout.LayoutParams.MATCH_PARENT, Gravity.END).apply {
            setMargins(0, 20, 20, 20)
        })
        root.setOnClickListener { onClose() }
        panel.setOnClickListener { /* consume */ }
        return root
    }
}
