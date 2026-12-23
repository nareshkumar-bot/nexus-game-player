package com.nexus.gameplayer.service

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.*

object FpsConfigPanel {
    fun build(ctx: Context, isEnabled: Boolean, onToggleHud: (Boolean) -> Unit, onChanged: () -> Unit, onClose: () -> Unit): View {
        val prefs = ctx.getSharedPreferences("nexus_settings", Context.MODE_PRIVATE)
        val root = FrameLayout(ctx).apply { setBackgroundColor(Color.parseColor("#88000000")) }

        val panel = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(34, 24, 34, 22)
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#E60D3856"), Color.parseColor("#EC071E30"), Color.parseColor("#F004121F"))
            ).apply {
                setStroke(3, Color.parseColor("#B320E3FF"))
                cornerRadius = 32f
            }
        }

        panel.addView(TextView(ctx).apply {
            text = "FPS & HUD MONITOR"
            setTextColor(Color.parseColor("#20E3FF"))
            textSize = 15f; setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER; setPadding(0, 0, 0, 12)
        })

        val scroll = ScrollView(ctx)
        val body = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(body)

        fun addSwitch(label: String, checked: Boolean, onSet: (Boolean) -> Unit) {
            val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, 6, 0, 6) }
            row.addView(TextView(ctx).apply {
                text = label; setTextColor(Color.WHITE); textSize = 13f
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            row.addView(Switch(ctx).apply {
                isChecked = checked
                setOnCheckedChangeListener { _, b -> onSet(b); onChanged() }
            })
            body.addView(row)
        }

        fun addSection(t: String) {
            body.addView(TextView(ctx).apply {
                text = t; setTextColor(Color.parseColor("#64748B"))
                textSize = 11f; setTypeface(null, Typeface.BOLD); setPadding(0, 12, 0, 4)
            })
        }

        addSwitch("Enable HUD Monitor", isEnabled) { onToggleHud(it) }

        addSection("VISIBLE METRICS")
        addSwitch("Live FPS Counter", prefs.getBoolean("fps_show_fps", true)) { prefs.edit().putBoolean("fps_show_fps", it).apply() }
        addSwitch("Device Temperature (°C)", prefs.getBoolean("fps_show_temp", true)) { prefs.edit().putBoolean("fps_show_temp", it).apply() }
        addSwitch("Free RAM (MB)", prefs.getBoolean("fps_show_ram", true)) { prefs.edit().putBoolean("fps_show_ram", it).apply() }
        addSwitch("Battery Percentage (%)", prefs.getBoolean("fps_show_bat", false)) { prefs.edit().putBoolean("fps_show_bat", it).apply() }
        addSwitch("Live Clock (Time)", prefs.getBoolean("fps_show_clock", false)) { prefs.edit().putBoolean("fps_show_clock", it).apply() }
        addSwitch("Engine Status (0ms)", prefs.getBoolean("fps_show_engine", false)) { prefs.edit().putBoolean("fps_show_engine", it).apply() }
        addSwitch("Live Key Press Display", prefs.getBoolean("fps_show_key", false)) { prefs.edit().putBoolean("fps_show_key", it).apply() }

        addSection("APPEARANCE")
        val curSize = prefs.getInt("hud_size", 11)
        val sizeTv = TextView(ctx).apply { text = "Text Size: ${curSize}sp"; setTextColor(Color.WHITE); textSize = 12f; setPadding(0, 6, 0, 2) }
        body.addView(sizeTv)
        body.addView(SeekBar(ctx).apply {
            max = 7; progress = (curSize - 9).coerceIn(0, 7)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, f: Boolean) { val v = p + 9; sizeTv.text = "Text Size: ${v}sp"; prefs.edit().putInt("hud_size", v).apply(); onChanged() }
                override fun onStartTrackingTouch(s: SeekBar?) {}; override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        })

        val curAlpha = prefs.getInt("hud_bg_alpha", 85)
        val alphaTv = TextView(ctx).apply { text = "Background Opacity: $curAlpha%"; setTextColor(Color.WHITE); textSize = 12f; setPadding(0, 8, 0, 2) }
        body.addView(alphaTv)
        body.addView(SeekBar(ctx).apply {
            max = 100; progress = curAlpha.coerceIn(0, 100)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, f: Boolean) { alphaTv.text = "Background Opacity: $p%"; prefs.edit().putInt("hud_bg_alpha", p).apply(); onChanged() }
                override fun onStartTrackingTouch(s: SeekBar?) {}; override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        })

        val colorRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; setPadding(0, 12, 0, 8) }
        listOf("#20E3FF", "#22C55E", "#F59E0B", "#FF2E54", "#FFFFFF").forEach { hex ->
            colorRow.addView(View(ctx).apply {
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor(hex)); setStroke(3, Color.WHITE) }
                layoutParams = LinearLayout.LayoutParams(54, 54).apply { setMargins(10, 0, 10, 0) }
                setOnClickListener { prefs.edit().putString("hud_color", hex).apply(); onChanged() }
            })
        }
        body.addView(colorRow)
        panel.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

        val btnRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = 12 }
        }
        val closeBtn = TextView(ctx).apply {
            text = "CLOSE"; setTextColor(Color.WHITE); textSize = 13f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER; setPadding(0, 14, 0, 14)
            background = GradientDrawable().apply { setColor(Color.parseColor("#CC143D59")); cornerRadius = 18f }
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = 8 }
            setOnClickListener { onClose() }
        }
        val saveBtn = TextView(ctx).apply {
            text = "SAVE"; setTextColor(Color.BLACK); textSize = 13f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER; setPadding(0, 14, 0, 14)
            background = GradientDrawable().apply { setColor(Color.parseColor("#20E3FF")); cornerRadius = 18f }
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = 8 }
            setOnClickListener { onChanged(); Toast.makeText(ctx, "HUD Saved!", Toast.LENGTH_SHORT).show(); onClose() }
        }
        btnRow.addView(closeBtn); btnRow.addView(saveBtn)
        panel.addView(btnRow)

        root.addView(panel, FrameLayout.LayoutParams(780, FrameLayout.LayoutParams.MATCH_PARENT, Gravity.END).apply { setMargins(0, 20, 20, 20) })
        root.setOnClickListener { onClose() }
        panel.setOnClickListener { }
        return root
    }
}
