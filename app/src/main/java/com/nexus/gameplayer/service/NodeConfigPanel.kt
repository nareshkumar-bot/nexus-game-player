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
                setColor(Color.parseColor("#F21A2232"))
                setStroke(3, Color.parseColor("#3485FF"))
                cornerRadius = 32f
            }
        }
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 24, 28, 24)
        }
        scroll.addView(box)

        val isView = node.kind == "VIEW"
        box.addView(TextView(ctx).apply {
            text = if (isView) "VIEW / AIM LOCK CONFIG" else "BUTTON CONFIGURATION"
            setTextColor(Color.parseColor("#00D2FF"))
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
        })

        // Hotkey MODIFY row (listens to real keyboard & mouse clicks)
        val hotkeyRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 18, 0, 12)
        }
        val keyTxt = TextView(ctx).apply {
            text = "Hotkey: ${node.label}"
            setTextColor(Color.WHITE)
            textSize = 14f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        var listening = false
        val modBtn = TextView(ctx).apply {
            text = "MODIFY"
            setTextColor(Color.WHITE)
            textSize = 12f
            setPadding(28, 12, 28, 12)
            isFocusable = true
            isFocusableInTouchMode = true
            background = GradientDrawable().apply { setColor(Color.parseColor("#3485FF")); cornerRadius = 18f }
        }
        modBtn.setOnClickListener {
            listening = true
            modBtn.text = "PRESS KEY / CLICK..."
            modBtn.requestFocus()
        }
        modBtn.setOnKeyListener { _, keyCode, event ->
            if (listening && event.action == KeyEvent.ACTION_DOWN) {
                val name = KeyEvent.keyCodeToString(keyCode).removePrefix("KEYCODE_")
                node.label = name
                keyTxt.text = "Hotkey: $name"
                modBtn.text = "MODIFY"
                listening = false
                onUpdated()
                true
            } else false
        }
        modBtn.setOnGenericMotionListener { _, ev ->
            if (listening && ev.action == MotionEvent.ACTION_BUTTON_PRESS) {
                val m = when (ev.actionButton) {
                    MotionEvent.BUTTON_PRIMARY -> "Mouse-L"
                    MotionEvent.BUTTON_SECONDARY -> "Mouse-R"
                    MotionEvent.BUTTON_TERTIARY -> "Mouse-M"
                    else -> "Mouse"
                }
                node.label = m; keyTxt.text = "Hotkey: $m"; modBtn.text = "MODIFY"; listening = false; onUpdated(); true
            } else false
        }
        hotkeyRow.addView(keyTxt); hotkeyRow.addView(modBtn)
        box.addView(hotkeyRow)

        // Quick Mouse/Key Chips
        val quickRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, 4, 0, 12) }
        listOf("Mouse-L", "Mouse-R", "R-Ctrl", "Space", "M").forEach { k ->
            quickRow.addView(TextView(ctx).apply {
                text = k; textSize = 10f; setTextColor(Color.WHITE); setPadding(14, 8, 14, 8)
                background = GradientDrawable().apply { setColor(Color.parseColor("#303A49")); cornerRadius = 14f }
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { rightMargin = 8 }
                setOnClickListener { node.label = k; keyTxt.text = "Hotkey: $k"; onUpdated() }
            })
        }
        box.addView(quickRow)

        if (isView) {
            fun addSlider(title: String, initVal: Int, onChange: (Int) -> Unit) {
                val lbl = TextView(ctx).apply { text = "$title: $initVal"; setTextColor(Color.WHITE); textSize = 12f; setPadding(0, 10, 0, 4) }
                val sb = SeekBar(ctx).apply {
                    max = 1000; progress = initVal
                    setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                        override fun onProgressChanged(s: SeekBar?, p: Int, f: Boolean) { lbl.text = "$title: $p"; onChange(p) }
                        override fun onStartTrackingTouch(s: SeekBar?) {}
                        override fun onStopTrackingTouch(s: SeekBar?) {}
                    })
                }
                box.addView(lbl); box.addView(sb)
            }
            addSlider("Horizontal Sensitivity", node.sensX) { node.sensX = it }
            addSlider("Vertical Sensitivity", node.sensY) { node.sensY = it }
            box.addView(Switch(ctx).apply { text = "Free Fire Prevent View Freezing"; setTextColor(Color.WHITE); isChecked = true })
            box.addView(Switch(ctx).apply { text = "Free Fire Premium Sensitivity"; setTextColor(Color.WHITE); isChecked = true })
        } else {
            val modeRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, 8, 0, 12) }
            listOf("Press", "Tap", "Crazy Tap", "Hold").forEach { mode ->
                modeRow.addView(TextView(ctx).apply {
                    text = mode; textSize = 11f; setTextColor(Color.WHITE); setPadding(16, 10, 16, 10)
                    background = GradientDrawable().apply {
                        setColor(Color.parseColor(if (node.touchMode == mode) "#3485FF" else "#303A49"))
                        cornerRadius = 14f
                    }
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { rightMargin = 8 }
                    setOnClickListener { node.touchMode = mode; onUpdated(); Toast.makeText(ctx, "Mode: $mode", Toast.LENGTH_SHORT).show() }
                })
            }
            box.addView(modeRow)
            box.addView(Switch(ctx).apply {
                text = "Reset Controlling View Finger"; setTextColor(Color.WHITE); isChecked = node.resetView
                setOnCheckedChangeListener { _, b -> node.resetView = b }
            })
            box.addView(Switch(ctx).apply {
                text = "Reset Joystick"; setTextColor(Color.WHITE); isChecked = node.resetJoy
                setOnCheckedChangeListener { _, b -> node.resetJoy = b }
            })
        }

        val closeBtn = TextView(ctx).apply {
            text = "CLOSE"; gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 13f; setPadding(0, 16, 0, 16)
            background = GradientDrawable().apply { setColor(Color.parseColor("#3485FF")); cornerRadius = 20f }
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = 16 }
            setOnClickListener { onClose() }
        }
        box.addView(closeBtn)
        return scroll
    }
}
