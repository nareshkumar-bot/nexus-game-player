package com.nexus.gameplayer.service

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.*
import android.widget.*

object NodeConfigPanel {
    fun build(ctx: Context, node: KeyNode, onUpdated: () -> Unit, onClose: () -> Unit): View {
        val scroll = ScrollView(ctx).apply {
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#F51A2232"))
                setStroke(3, Color.parseColor("#3485FF"))
                cornerRadius = 30f
            }
        }
        val box = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; setPadding(28, 22, 28, 22) }
        scroll.addView(box)

        fun title(txt: String) = TextView(ctx).apply {
            text = txt; setTextColor(Color.parseColor("#00D2FF")); textSize = 15f; setTypeface(null, Typeface.BOLD)
        }
        fun addSlider(label: String, maxVal: Int, initVal: Int, onChange: (Int) -> Unit) {
            val tv = TextView(ctx).apply { text = "$label: $initVal"; setTextColor(Color.WHITE); textSize = 12f; setPadding(0, 12, 0, 2) }
            val sb = SeekBar(ctx).apply {
                max = maxVal; progress = initVal.coerceIn(0, maxVal)
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(s: SeekBar?, p: Int, f: Boolean) { tv.text = "$label: $p"; onChange(p) }
                    override fun onStartTrackingTouch(s: SeekBar?) {}; override fun onStopTrackingTouch(s: SeekBar?) {}
                })
            }
            box.addView(tv); box.addView(sb)
        }
        fun addKeyBinder(prefix: String, current: String, onBound: (String) -> Unit) {
            val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, 10, 0, 6) }
            val tv = TextView(ctx).apply { text = "$prefix: $current"; setTextColor(Color.WHITE); textSize = 13f; layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f) }
            var listening = false
            val btn = TextView(ctx).apply {
                text = "MODIFY"; setTextColor(Color.WHITE); textSize = 11f; setPadding(24, 10, 24, 10)
                isFocusable = true; isFocusableInTouchMode = true
                background = GradientDrawable().apply { setColor(Color.parseColor("#3485FF")); cornerRadius = 16f }
            }
            btn.setOnClickListener { listening = true; btn.text = "PRESS KEY..."; btn.requestFocus() }
            btn.setOnKeyListener { _, kc, ev ->
                if (listening && ev.action == KeyEvent.ACTION_DOWN) {
                    val k = KeyEvent.keyCodeToString(kc).removePrefix("KEYCODE_")
                    tv.text = "$prefix: $k"; btn.text = "MODIFY"; listening = false; onBound(k); onUpdated(); true
                } else false
            }
            btn.setOnGenericMotionListener { _, ev ->
                if (listening && ev.action == MotionEvent.ACTION_BUTTON_PRESS) {
                    val m = when (ev.actionButton) {
                        MotionEvent.BUTTON_PRIMARY -> "Mouse-L"
                        MotionEvent.BUTTON_SECONDARY -> "Mouse-R"
                        else -> "Mouse-M"
                    }
                    tv.text = "$prefix: $m"; btn.text = "MODIFY"; listening = false; onBound(m); onUpdated(); true
                } else false
            }
            row.addView(tv); row.addView(btn); box.addView(row)
        }
        fun addChips(options: List<String>, selected: String, onSelect: (String) -> Unit) {
            val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, 8, 0, 8) }
            options.forEach { opt ->
                row.addView(TextView(ctx).apply {
                    text = opt; textSize = 10f; setTextColor(Color.WHITE); setPadding(14, 10, 14, 10)
                    background = GradientDrawable().apply { setColor(Color.parseColor(if (selected == opt) "#3485FF" else "#303A49")); cornerRadius = 14f }
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { rightMargin = 8 }
                    setOnClickListener { onSelect(opt); onUpdated(); Toast.makeText(ctx, "Selected: $opt", Toast.LENGTH_SHORT).show() }
                })
            }
            box.addView(row)
        }

        when (node.kind) {
            "JOYSTICK" -> {
                box.addView(title("JOYSTICK CONFIGURATION"))
                addSlider("Radius", 360, node.radius) { node.radius = it.coerceAtLeast(90); onUpdated() }
                box.addView(Switch(ctx).apply { text = "Stop moving on opposite direction"; setTextColor(Color.WHITE); isChecked = node.stopOpposite; setOnCheckedChangeListener { _, b -> node.stopOpposite = b } })
                addChips(listOf("WASD", "Arrows"), if (node.keyUp == "DPAD_UP") "Arrows" else "WASD") { mode ->
                    if (mode == "Arrows") { node.keyUp = "DPAD_UP"; node.keyDown = "DPAD_DOWN"; node.keyLeft = "DPAD_LEFT"; node.keyRight = "DPAD_RIGHT"; node.label = "ARROWS" }
                    else { node.keyUp = "W"; node.keyDown = "S"; node.keyLeft = "A"; node.keyRight = "D"; node.label = "WASD" }
                }
                addKeyBinder("Forward", node.keyUp) { node.keyUp = it }
                addKeyBinder("Backward", node.keyDown) { node.keyDown = it }
                addKeyBinder("Left", node.keyLeft) { node.keyLeft = it }
                addKeyBinder("Right", node.keyRight) { node.keyRight = it }
            }
            "VIEW" -> {
                box.addView(title("FPS VIEW / AIM LOCK"))
                addKeyBinder("Switch Mouse/View Hotkey", node.label) { node.label = it }
                addKeyBinder("Reset View Hotkey", node.resetViewKey) { node.resetViewKey = it }
                addChips(listOf("Center", "Customized", "Last-Hidden"), node.mousePosMode) { node.mousePosMode = it }
                box.addView(Switch(ctx).apply { text = "FreeFire Prevent View Freezing"; setTextColor(Color.WHITE); isChecked = node.preventFreeze; setOnCheckedChangeListener { _, b -> node.preventFreeze = b } })
                box.addView(Switch(ctx).apply { text = "FreeFire Premium Sensitivity"; setTextColor(Color.WHITE); isChecked = node.premiumSens; setOnCheckedChangeListener { _, b -> node.premiumSens = b } })
                addSlider("Horizontal Sensitivity", 1000, node.sensX) { node.sensX = it }
                addSlider("Vertical Sensitivity", 1000, node.sensY) { node.sensY = it }
                addSlider("Release Delay (ms)", 100, node.releaseDelay) { node.releaseDelay = it }
                addSlider("Press Delay (ms)", 100, node.pressDelay) { node.pressDelay = it }
            }
            "MACRO" -> {
                box.addView(title("MACRO CONFIGURATION"))
                addKeyBinder("Macro Trigger Hotkey", node.label) { node.label = it }
                addKeyBinder("Terminate Hotkey", node.macroTermKey) { node.macroTermKey = it }
                addChips(listOf("Key Down", "Key Up", "Loop", "Down/Up"), node.macroType) { node.macroType = it }
                addSlider("Tap Repeat Count", 15, node.macroRepeat) { node.macroRepeat = it.coerceAtLeast(1) }
                addSlider("Step Delay (ms)", 300, node.macroDelayMs) { node.macroDelayMs = it.coerceAtLeast(20) }
            }
            "LOOK", "PICK" -> {
                box.addView(title(if (node.kind == "LOOK") "FREE LOOK CONFIG" else "MOUSE PICK CONFIG"))
                addKeyBinder("Hotkey", node.label) { node.label = it }
                addSlider("Sensitivity", 1000, node.sensX) { node.sensX = it }
                box.addView(Switch(ctx).apply { text = "Reset on edge"; setTextColor(Color.WHITE); isChecked = node.resetOnEdge; setOnCheckedChangeListener { _, b -> node.resetOnEdge = b } })
            }
            else -> {
                box.addView(title("${node.kind} CONFIGURATION"))
                addKeyBinder("Hotkey", node.label) { node.label = it }
                addChips(listOf("Press", "Tap", "Crazy Tap", "Hold"), node.touchMode) { node.touchMode = it }
                addSlider("Tap Duration (ms)", 200, node.tapDuration) { node.tapDuration = it }
                addSlider("Tap Interval (ms)", 200, node.tapInterval) { node.tapInterval = it }
                box.addView(Switch(ctx).apply { text = "Reset Controlling View Finger"; setTextColor(Color.WHITE); isChecked = node.resetView; setOnCheckedChangeListener { _, b -> node.resetView = b } })
                box.addView(Switch(ctx).apply { text = "Reset Joystick"; setTextColor(Color.WHITE); isChecked = node.resetJoy; setOnCheckedChangeListener { _, b -> node.resetJoy = b } })
                box.addView(Switch(ctx).apply { text = "Switch Mouse Display State"; setTextColor(Color.WHITE); isChecked = node.switchMouse; setOnCheckedChangeListener { _, b -> node.switchMouse = b } })
            }
        }

        box.addView(TextView(ctx).apply {
            text = "CLOSE"; gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 13f; setPadding(0, 16, 0, 16)
            background = GradientDrawable().apply { setColor(Color.parseColor("#3485FF")); cornerRadius = 20f }
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = 16 }
            setOnClickListener { onClose() }
        })
        return scroll
    }
}
