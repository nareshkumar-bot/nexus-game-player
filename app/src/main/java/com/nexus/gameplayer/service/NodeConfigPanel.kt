package com.nexus.gameplayer.service

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.*
import android.widget.*

object NodeConfigPanel {
    @Volatile var onConfigKey: ((String) -> Boolean)? = null

    fun build(ctx: Context, node: KeyNode, onUpdated: () -> Unit, onClose: () -> Unit): View {
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(26, 20, 26, 20)
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#E60D3856"), Color.parseColor("#EC071E30"), Color.parseColor("#F004121F"))
            ).apply {
                setStroke(3, Color.parseColor("#B320E3FF"))
                cornerRadius = 30f
            }
        }

        fun finishClose(save: Boolean) {
            onConfigKey = null
            runCatching { if (save) onUpdated() }
            runCatching { onClose() }
        }

        // Draggable Header
        val header = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        header.addView(TextView(ctx).apply {
            text = when (node.kind) {
                "JOYSTICK" -> "JOYSTICK CONFIGURATION"
                "VIEW" -> "AIM LOCK / VIEW CONFIG"
                "MACRO" -> "MACRO CONFIGURATION"
                "SWIPE" -> "SWIPE CONFIGURATION"
                else -> "BUTTON CONFIGURATION"
            }
            setTextColor(Color.parseColor("#20E3FF")); textSize = 14f; setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        header.addView(TextView(ctx).apply {
            text = "✕"; setTextColor(Color.WHITE); textSize = 16f; setPadding(18, 6, 18, 6)
            setOnClickListener { finishClose(false) }
        })
        var dX = 0f; var dY = 0f
        header.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { dX = root.x - e.rawX; dY = root.y - e.rawY; true }
                MotionEvent.ACTION_MOVE -> { root.x = e.rawX + dX; root.y = e.rawY + dY; true }
                else -> false
            }
        }
        root.addView(header)

        val scroll = ScrollView(ctx)
        val box = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 6, 0, 8) }
        scroll.addView(box)

        fun addDivider() {
            box.addView(View(ctx).apply {
                setBackgroundColor(Color.parseColor("#4420E3FF"))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 2).apply { setMargins(0, 10, 0, 8) }
            })
        }

        fun addStepperSlider(label: String, minVal: Int, maxVal: Int, step: Int, initVal: Int, suffix: String = "", onChange: (Int) -> Unit): LinearLayout {
            val wrap = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 6, 0, 6) }
            var cur = initVal.coerceIn(minVal, maxVal)
            val tv = TextView(ctx).apply { text = "$label: $cur$suffix"; setTextColor(Color.WHITE); textSize = 12f; setPadding(0, 0, 0, 4) }
            wrap.addView(tv)
            val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            lateinit var sb: SeekBar
            fun applyVal(v: Int) {
                cur = v.coerceIn(minVal, maxVal)
                tv.text = "$label: $cur$suffix"
                if (sb.progress != cur - minVal) sb.progress = cur - minVal
                runCatching { onChange(cur) }
            }
            val repeatHandler = android.os.Handler(android.os.Looper.getMainLooper())
            fun stepBtn(sym: String, delta: Int) = TextView(ctx).apply {
                text = sym; setTextColor(Color.parseColor(if (OverlayPrefs.isFireMode(ctx)) "#FF8C2B" else "#20E3FF")); textSize = 16f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor(if (OverlayPrefs.isFireMode(ctx)) "#B34D1906" else "#B30F344D"))
                    setStroke(2, Color.parseColor(if (OverlayPrefs.isFireMode(ctx)) "#FF8C2B" else "#20E3FF"))
                }
                layoutParams = LinearLayout.LayoutParams(54, 54)
                val repeater = object : Runnable {
                    override fun run() {
                        applyVal(cur + delta)
                        repeatHandler.postDelayed(this, 42L)
                    }
                }
                setOnTouchListener { v, e ->
                    when (e.action) {
                        MotionEvent.ACTION_DOWN -> {
                            v.parent?.requestDisallowInterceptTouchEvent(true)
                            applyVal(cur + delta)
                            repeatHandler.removeCallbacks(repeater)
                            repeatHandler.postDelayed(repeater, 300L)
                            true
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            repeatHandler.removeCallbacks(repeater)
                            true
                        }
                        else -> false
                    }
                }
            }
            sb = SeekBar(ctx).apply {
                max = (maxVal - minVal).coerceAtLeast(1); progress = cur - minVal
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(12, 0, 12, 0) }
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) { if (fromUser) applyVal(p + minVal) }
                    override fun onStartTrackingTouch(s: SeekBar?) {}
                    override fun onStopTrackingTouch(s: SeekBar?) {}
                })
            }
            row.addView(stepBtn("−", -step)); row.addView(sb); row.addView(stepBtn("+", step))
            wrap.addView(row); box.addView(wrap)
            return wrap
        }

        fun addKeyBinder(prefix: String, current: String, onBound: (String) -> Unit) {
            val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, 8, 0, 6) }
            val tv = TextView(ctx).apply { text = "$prefix:$current"; setTextColor(Color.WHITE); textSize = 13f; setTypeface(null, Typeface.BOLD); layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f) }
            val btn = TextView(ctx).apply {
                text = "MODIFY"; setTextColor(Color.BLACK); textSize = 11f; setTypeface(null, Typeface.BOLD); setPadding(22, 10, 22, 10)
                isFocusable = true; isFocusableInTouchMode = true
                background = GradientDrawable().apply { setColor(Color.parseColor("#20E3FF")); cornerRadius = 16f }
            }
            fun commitKey(k: String) {
                onConfigKey = null; tv.text = "$prefix:$k"; btn.text = "MODIFY"
                btn.background = GradientDrawable().apply { setColor(Color.parseColor("#20E3FF")); cornerRadius = 16f }
                runCatching { onBound(k); onUpdated() }
            }
            btn.setOnClickListener {
                btn.text = "PRESS KEY..."
                btn.background = GradientDrawable().apply { setColor(Color.parseColor("#F59E0B")); cornerRadius = 16f }
                btn.requestFocus()
                onConfigKey = { k -> commitKey(k); true }
            }
            btn.setOnKeyListener { _, kc, ev ->
                if (onConfigKey != null && ev.action == KeyEvent.ACTION_DOWN) {
                    commitKey(KeyEvent.keyCodeToString(kc).removePrefix("KEYCODE_")); true
                } else false
            }
            row.addView(tv); row.addView(btn); box.addView(row)
        }

        fun addSwitchRow(label: String, initVal: Boolean, onToggle: (Boolean) -> Unit) {
            val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, 6, 0, 6) }
            row.addView(TextView(ctx).apply { text = label; setTextColor(Color.WHITE); textSize = 13f; layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f) })
            row.addView(Switch(ctx).apply { isChecked = initVal; setOnCheckedChangeListener { _, b -> runCatching { onToggle(b); onUpdated() } } })
            box.addView(row)
        }

        fun addChipGrid(options: List<String>, cols: Int, initSel: String, onSelect: (String) -> Unit) {
            val wrap = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 6, 0, 6) }
            var currentSel = initSel
            val views = mutableListOf<Pair<String, TextView>>()
            fun refresh() {
                views.forEach { (opt, tv) ->
                    val active = opt == currentSel
                    tv.background = GradientDrawable().apply { setColor(Color.parseColor(if (active) "#20E3FF" else "#B30F344D")); setStroke(2, Color.parseColor(if (active) "#20E3FF" else "#CC143D59")); cornerRadius = 14f }
                    tv.setTextColor(if (active) Color.BLACK else Color.WHITE)
                }
            }
            options.chunked(cols).forEach { rowOpts ->
                val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, 4, 0, 4) }
                rowOpts.forEach { opt ->
                    val tv = TextView(ctx).apply {
                        text = opt; textSize = 11f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER; setPadding(8, 12, 8, 12)
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(4, 0, 4, 0) }
                        setOnClickListener { currentSel = opt; refresh(); runCatching { onSelect(opt); onUpdated() } }
                    }
                    views.add(opt to tv); row.addView(tv)
                }
                wrap.addView(row)
            }
            refresh(); box.addView(wrap)
        }

        when (node.kind) {
            "JOYSTICK" -> {
                addDivider()
                addStepperSlider("Radius", 90, 340, 10, node.radius, "px") { node.radius = it; onUpdated() }
                addSwitchRow("Stop on Opposite Direction", node.stopOpposite) { node.stopOpposite = it }
                addChipGrid(listOf("WASD", "Arrows"), 2, if (node.keyUp == "DPAD_UP") "Arrows" else "WASD") { mode ->
                    if (mode == "Arrows") { node.keyUp = "DPAD_UP"; node.keyDown = "DPAD_DOWN"; node.keyLeft = "DPAD_LEFT"; node.keyRight = "DPAD_RIGHT"; node.label = "ARROWS" }
                    else { node.keyUp = "W"; node.keyDown = "S"; node.keyLeft = "A"; node.keyRight = "D"; node.label = "WASD" }
                }
                addKeyBinder("Forward", node.keyUp) { node.keyUp = it }
                addKeyBinder("Backward", node.keyDown) { node.keyDown = it }
                addKeyBinder("Left", node.keyLeft) { node.keyLeft = it }
                addKeyBinder("Right", node.keyRight) { node.keyRight = it }
            }
            "VIEW" -> {
                addDivider()
                addKeyBinder("Lock / Unlock Hotkey", node.label) { node.label = it }
                addKeyBinder("Reset View Hotkey", node.resetViewKey) { node.resetViewKey = it }
                addDivider()
                addChipGrid(listOf("Center", "Customized", "Last-Hidden"), 3, node.mousePosMode) { node.mousePosMode = it }
                addSwitchRow("FreeFire Prevent View Freezing", node.preventFreeze) { node.preventFreeze = it }
                addStepperSlider("Horizontal Sensitivity", 0, 1000, 1, node.sensX) { node.sensX = it; onUpdated() }
                addStepperSlider("Vertical Sensitivity", 0, 1000, 1, node.sensY) { node.sensY = it; onUpdated() }
            }
            "SWIPE" -> {
                addDivider()
                addKeyBinder("Swipe Hotkey", node.label) { node.label = it }
                addStepperSlider("Swipe Speed (lower = faster)", 25, 600, 15, node.swipeSpeed, "ms") { node.swipeSpeed = it }
            }
            "MACRO" -> {
                addDivider()
                addKeyBinder("Macro Trigger Hotkey", node.label) { node.label = it }
                addKeyBinder("Terminate Hotkey", node.macroTermKey) { node.macroTermKey = it }
                addChipGrid(listOf("Key Down", "Key Up", "Loop", "Down/Up"), 2, node.macroType) { node.macroType = it }
                addStepperSlider("Tap Repeat Count", 1, 15, 1, node.macroRepeat) { node.macroRepeat = it }
                addStepperSlider("Step Delay", 20, 300, 10, node.macroDelayMs, "ms") { node.macroDelayMs = it }
            }
            else -> {
                addDivider()
                addKeyBinder("Hotkey", node.label) { node.label = it }
                addDivider()
                box.addView(TextView(ctx).apply { text = "Trigger Mode"; setTextColor(Color.parseColor("#94A3B8")); textSize = 11f; setTypeface(null, Typeface.BOLD) })
                var durSlider: LinearLayout? = null
                var intSlider: LinearLayout? = null
                fun syncSliders(mode: String) {
                    durSlider?.visibility = if (mode in listOf("Tap", "Crazy Tap", "Down/Up Tap", "Up Trigger")) View.VISIBLE else View.GONE
                    intSlider?.visibility = if (mode == "Crazy Tap") View.VISIBLE else View.GONE
                }
                addChipGrid(listOf("Press", "Tap", "Crazy Tap", "Down/Up Tap", "Up Trigger", "Hold"), 3, node.touchMode) { mode ->
                    node.touchMode = mode; syncSliders(mode)
                }
                durSlider = addStepperSlider("Tap Delay / Hold", 0, 200, 5, node.tapDuration.coerceIn(0, 200), "ms") { node.tapDuration = it }
                intSlider = addStepperSlider("Crazy Tap Speed (lower = faster)", 10, 200, 5, node.tapInterval.coerceIn(10, 200), "ms") { node.tapInterval = it }
                syncSliders(node.touchMode)
                addDivider()
                addSwitchRow("Reset Controlling View Finger", node.resetView) { node.resetView = it }
                addSwitchRow("Reset Joystick", node.resetJoy) { node.resetJoy = it }
                addSwitchRow("Switch Mouse Display State", node.switchMouse) { node.switchMouse = it }
            }
        }

        // Scrollable body capped nicely so bottom SAVE/CLOSE are always visible
        root.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 460))

        val btnRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = 12 }
        }
        val closeBtn = TextView(ctx).apply {
            text = "CLOSE"; gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 13f; setTypeface(null, Typeface.BOLD); setPadding(0, 14, 0, 14)
            background = GradientDrawable().apply { setColor(Color.parseColor("#CC143D59")); cornerRadius = 18f }
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = 8 }
            setOnClickListener { finishClose(false) }
        }
        val saveBtn = TextView(ctx).apply {
            text = "SAVE"; gravity = Gravity.CENTER; setTextColor(Color.BLACK); textSize = 13f; setTypeface(null, Typeface.BOLD); setPadding(0, 14, 0, 14)
            background = GradientDrawable().apply { setColor(Color.parseColor("#20E3FF")); cornerRadius = 18f }
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = 8 }
            setOnClickListener { finishClose(true) }
        }
        btnRow.addView(closeBtn); btnRow.addView(saveBtn)
        root.addView(btnRow)
        return root
    }
}
