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
            setPadding(36, 28, 36, 28)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#F2111827"))
                setStroke(3, Color.parseColor("#00D2FF"))
                cornerRadius = 32f
            }
        }

        val title = TextView(ctx).apply {
            text = "BASIC SETTINGS"
            setTextColor(Color.parseColor("#00D2FF"))
            textSize = 16f; setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER; setPadding(0, 0, 0, 18)
        }
        panel.addView(title)

        val scroll = ScrollView(ctx)
        val body = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(body)

        fun addSection(label: String) {
            body.addView(TextView(ctx).apply {
                text = label; setTextColor(Color.parseColor("#94A3B8"))
                textSize = 11f; setTypeface(null, Typeface.BOLD); setPadding(0, 14, 0, 6)
            })
        }

        fun addSlider(label: String, min: Int, max: Int, cur: Int, suffix: String, onSet: (Int) -> Unit) {
            val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            val tv = TextView(ctx).apply {
                text = "$label: $cur$suffix"; setTextColor(Color.WHITE); textSize = 13f
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            row.addView(tv)
            body.addView(row)
            val sb = SeekBar(ctx).apply {
                this.max = max - min
                progress = (cur - min).coerceIn(0, max - min)
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                        val v = p + min; tv.text = "$label: $v$suffix"; onSet(v); onChanged()
                    }
                    override fun onStartTrackingTouch(s: SeekBar?) {}
                    override fun onStopTrackingTouch(s: SeekBar?) {}
                })
            }
            body.addView(sb)
        }

        // 1. Basic Settings
        addSection("BASIC")
        val touchRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, 6, 0, 10) }
        touchRow.addView(TextView(ctx).apply {
            text = "Show Touch Point"; setTextColor(Color.WHITE); textSize = 13f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        touchRow.addView(Switch(ctx).apply {
            isChecked = prefs.getBoolean("show_touch", false)
            setOnCheckedChangeListener { _, chk -> prefs.edit().putBoolean("show_touch", chk).apply(); onChanged() }
        })
        body.addView(touchRow)

        addSlider("Keymap Transparency", 0, 100, prefs.getInt("keymap_alpha", 80), "%") {
            prefs.edit().putInt("keymap_alpha", it).apply()
        }

        // 2. Mouse Settings
        addSection("MOUSE SETTINGS")
        val curSens = (prefs.getFloat("mouse_sens", 1.5f) * 10).toInt()
        addSlider("Mouse Pointer Sensitivity", 5, 50, curSens, "") {
            prefs.edit().putFloat("mouse_sens", it / 10f).apply()
        }

        // Polling Rate chips
        body.addView(TextView(ctx).apply { text = "Mouse Max Polling Rate"; setTextColor(Color.WHITE); textSize = 13f; setPadding(0, 12, 0, 6) })
        val pollRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        val rates = listOf("125Hz" to 8L, "250Hz" to 4L, "500Hz" to 2L, "No Limit" to 0L)
        val curPoll = prefs.getLong("poll_ms", 0L)
        val pollBtns = mutableListOf<Pair<TextView, Long>>()
        fun refreshPoll(sel: Long) {
            pollBtns.forEach { (b, v) ->
                b.background = GradientDrawable().apply {
                    setColor(Color.parseColor(if (v == sel) "#00D2FF" else "#1E293B"))
                    cornerRadius = 14f
                }
                b.setTextColor(if (v == sel) Color.BLACK else Color.WHITE)
            }
        }
        rates.forEach { (name, ms) ->
            val b = TextView(ctx).apply {
                text = name; textSize = 11f; gravity = Gravity.CENTER; setPadding(10, 14, 10, 14)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(4, 0, 4, 0) }
                setOnClickListener { prefs.edit().putLong("poll_ms", ms).apply(); refreshPoll(ms); onChanged() }
            }
            pollBtns.add(b to ms); pollRow.addView(b)
        }
        refreshPoll(curPoll)
        body.addView(pollRow)

        addSlider("Aim Smoothness (Jitter-Free)", 0, 80, prefs.getInt("aim_smooth", 25), "%") {
            prefs.edit().putInt("aim_smooth", it).apply()
        }
        val curBoost = (prefs.getFloat("cam_boost", 1.2f) * 10).toInt()
        addSlider("Camera Boost", 5, 30, curBoost, "x") {
            prefs.edit().putFloat("cam_boost", it / 10f).apply()
        }

        addSlider("Mouse Pointer Size", 14, 42, prefs.getInt("cursor_size", 24), "dp") {
            prefs.edit().putInt("cursor_size", it).apply()
        }

        // Pointer Style chips
        body.addView(TextView(ctx).apply { text = "Pointer Style"; setTextColor(Color.WHITE); textSize = 13f; setPadding(0, 12, 0, 6) })
        val styleRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        val styles = listOf("Cyan" to 0, "Green" to 1, "Red" to 2, "White" to 3)
        val curStyle = prefs.getInt("cursor_style", 0)
        val styleBtns = mutableListOf<Pair<TextView, Int>>()
        fun refreshStyle(sel: Int) {
            styleBtns.forEach { (b, v) ->
                b.background = GradientDrawable().apply {
                    setColor(Color.parseColor(if (v == sel) "#00D2FF" else "#1E293B"))
                    cornerRadius = 14f
                }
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

        val closeBtn = TextView(ctx).apply {
            text = "CLOSE"; setTextColor(Color.BLACK); textSize = 13f; setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER; setPadding(0, 18, 0, 18)
            background = GradientDrawable().apply { setColor(Color.parseColor("#00D2FF")); cornerRadius = 18f }
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = 16 }
            setOnClickListener { onClose() }
        }
        panel.addView(closeBtn)

        root.addView(panel, FrameLayout.LayoutParams(780, FrameLayout.LayoutParams.MATCH_PARENT, Gravity.END).apply {
            setMargins(0, 20, 20, 20)
        })
        root.setOnClickListener { onClose() }
        panel.setOnClickListener { /* consume */ }
        return root
    }
}
