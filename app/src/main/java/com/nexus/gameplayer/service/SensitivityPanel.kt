package com.nexus.gameplayer.service

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.*

object SensitivityPanel {
    @Volatile var onSensKey: ((String) -> Unit)? = null

    fun build(ctx: Context, onUpdated: () -> Unit, onClose: () -> Unit): View {
        val isFire = OverlayPrefs.isFireMode(ctx)
        val accentHex = if (isFire) "#FF8C2B" else "#20E3FF"
        val deepHex = if (isFire) "#FF4D00" else "#1A78FF"
        val chipHex = if (isFire) "#554D1906" else "#550D3856"
        val rimHex = if (isFire) "#CCFF9642" else "#B320E3FF"

        var smoothVal = OverlayPrefs.getSmoothSens(ctx)
        var pollingHz = OverlayPrefs.getPollingRate(ctx)
        var recoilKey = OverlayPrefs.getRecoilKey(ctx)
        var recoilY = OverlayPrefs.getRecoilStrength(ctx)
        var recoilX = OverlayPrefs.getRecoilX(ctx)
        var recoilSpeed = OverlayPrefs.getRecoilSpeed(ctx)
        var recoilLimit = OverlayPrefs.getRecoilLimit(ctx)

        val root = FrameLayout(ctx).apply { setBackgroundColor(Color.parseColor("#88000000")) }
        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(30, 24, 30, 24)
            elevation = 20f
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                if (isFire) intArrayOf(Color.parseColor("#F0451606"), Color.parseColor("#F2240A03"), Color.parseColor("#F5120401"))
                else intArrayOf(Color.parseColor("#F00D3856"), Color.parseColor("#F2071E30"), Color.parseColor("#F504121F"))
            ).apply {
                setStroke(3, Color.parseColor(rimHex))
                cornerRadius = 42f
            }
        }

        val hdr = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        hdr.addView(TextView(ctx).apply {
            text = "🎯 SENSITIVITY PRO ENGINE"
            setTextColor(Color.parseColor(accentHex))
            textSize = 15.5f; setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        hdr.addView(TextView(ctx).apply {
            text = "✕"; setTextColor(Color.WHITE); textSize = 16f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor(chipHex)) }
            layoutParams = LinearLayout.LayoutParams(64, 64)
            setOnClickListener { onSensKey = null; onClose() }
        })
        var dx = 0f; var dy = 0f
        hdr.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { dx = card.x - e.rawX; dy = card.y - e.rawY; true }
                MotionEvent.ACTION_MOVE -> { card.x = e.rawX + dx; card.y = e.rawY + dy; true }
                else -> false
            }
        }
        card.addView(hdr)

        val scroll = ScrollView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val body = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 12, 0, 8) }

        fun sectionTitle(txt: String) = TextView(ctx).apply {
            text = txt; setTextColor(Color.parseColor(accentHex)); textSize = 11.5f; setTypeface(null, Typeface.BOLD)
            setPadding(0, 14, 0, 6)
        }

        fun editableSliderRow(
            label: String,
            minVal: Int,
            maxVal: Int,
            initVal: Int,
            hintSub: String = "",
            onChange: (Int) -> Unit
        ): Pair<SeekBar, EditText> {
            var syncing = false
            val rowHdr = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            val lblCol = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            lblCol.addView(TextView(ctx).apply {
                text = label; setTextColor(Color.WHITE); textSize = 12.5f; setTypeface(null, Typeface.BOLD)
            })
            if (hintSub.isNotEmpty()) {
                lblCol.addView(TextView(ctx).apply {
                    text = hintSub; setTextColor(Color.parseColor("#9AC5DC")); textSize = 10f
                })
            }
            val edit = EditText(ctx).apply {
                setText(initVal.toString())
                setTextColor(Color.WHITE); textSize = 13f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                inputType = if (minVal < 0) InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_SIGNED else InputType.TYPE_CLASS_NUMBER
                setPadding(16, 8, 16, 8)
                background = GradientDrawable().apply {
                    setColor(Color.parseColor(chipHex)); setStroke(2, Color.parseColor(accentHex)); cornerRadius = 16f
                }
                layoutParams = LinearLayout.LayoutParams(150, LinearLayout.LayoutParams.WRAP_CONTENT)
            }
            rowHdr.addView(lblCol); rowHdr.addView(edit)
            body.addView(rowHdr)

            val sb = SeekBar(ctx).apply {
                max = maxVal - minVal
                progress = (initVal - minVal).coerceIn(0, maxVal - minVal)
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                        if (syncing) return
                        syncing = true
                        val v = p + minVal
                        edit.setText(v.toString())
                        edit.setSelection(edit.text.length)
                        onChange(v)
                        syncing = false
                    }
                    override fun onStartTrackingTouch(s: SeekBar?) {}
                    override fun onStopTrackingTouch(s: SeekBar?) {}
                })
            }
            edit.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    if (syncing) return
                    val raw = s?.toString()?.trim() ?: return
                    if (raw.isEmpty() || raw == "-") return
                    val parsed = raw.toIntOrNull() ?: return
                    val clamped = parsed.coerceIn(minVal, maxVal)
                    syncing = true
                    sb.progress = clamped - minVal
                    onChange(clamped)
                    syncing = false
                }
            })
            body.addView(sb, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = 8 })
            return sb to edit
        }

        fun keyBindRow(title: String, initialKey: String, onPicked: (String) -> Unit) {
            var cur = initialKey
            val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, 6, 0, 10) }
            row.addView(TextView(ctx).apply {
                text = title; setTextColor(Color.parseColor("#D6F2FF")); textSize = 12.5f; setTypeface(null, Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            val bindBtn = TextView(ctx).apply {
                text = if (cur == "Empty") "SET KEY" else "KEY: $cur"
                setTextColor(Color.WHITE); textSize = 11.5f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                setPadding(24, 12, 24, 12)
                background = GradientDrawable().apply { setColor(Color.parseColor(deepHex)); cornerRadius = 20f }
            }
            bindBtn.setOnClickListener {
                bindBtn.text = "PRESS KEY..."
                bindBtn.background = GradientDrawable().apply { setColor(Color.parseColor("#F59E0B")); cornerRadius = 20f }
                onSensKey = { k ->
                    cur = k; onPicked(k)
                    bindBtn.text = "KEY: $k"
                    bindBtn.background = GradientDrawable().apply { setColor(Color.parseColor(deepHex)); cornerRadius = 20f }
                    onSensKey = null
                }
            }
            val clrBtn = TextView(ctx).apply {
                text = "✕"; setTextColor(Color.parseColor("#FF8A8A")); textSize = 13f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                setPadding(18, 10, 18, 10)
                background = GradientDrawable().apply { setColor(Color.parseColor("#33EF4444")); cornerRadius = 18f }
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { marginStart = 10 }
                setOnClickListener {
                    onSensKey = null; cur = "Empty"; onPicked("Empty")
                    bindBtn.text = "SET KEY"
                    bindBtn.background = GradientDrawable().apply { setColor(Color.parseColor(deepHex)); cornerRadius = 20f }
                }
            }
            row.addView(bindBtn); row.addView(clrBtn)
            body.addView(row)
        }

        // 1. ULTRA SMOOTH MOUSE ENGINE (0 - 200)
        body.addView(sectionTitle("1. ULTRA SMOOTH MOUSE ENGINE (0 - 100)"))
        editableSliderRow(
            "Mouse Smoothness", 0, 100, smoothVal,
            "0 = Pure Raw 1:1 • 100 = Ultra Butter Smooth"
        ) { smoothVal = it }

        body.addView(TextView(ctx).apply {
            text = "Mouse Max Polling Rate"
            setTextColor(Color.WHITE); textSize = 12.5f; setTypeface(null, Typeface.BOLD)
            setPadding(0, 6, 0, 2)
        })
        body.addView(TextView(ctx).apply {
            text = "Lower saves CPU on low-end phones • No Limit = 0ms fastest"
            setTextColor(Color.parseColor("#9AC5DC")); textSize = 10f
            setPadding(0, 0, 0, 8)
        })
        val pollRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        val pollOptions = listOf(125 to "125Hz", 250 to "250Hz", 500 to "500Hz", 0 to "No Limit")
        val pollBtns = mutableListOf<Pair<Int, TextView>>()
        fun refreshPollChips() {
            pollBtns.forEach { (hz, tv) ->
                val sel = (pollingHz == hz)
                tv.setTextColor(if (sel) Color.WHITE else Color.parseColor("#B8D8EA"))
                tv.background = GradientDrawable().apply {
                    setColor(Color.parseColor(if (sel) deepHex else chipHex))
                    setStroke(2, Color.parseColor(if (sel) accentHex else "#44FFFFFF"))
                    cornerRadius = 18f
                }
            }
        }
        pollOptions.forEach { (hz, title) ->
            val btn = TextView(ctx).apply {
                text = title; textSize = 11.5f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                setPadding(6, 14, 6, 14)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    setMargins(4, 0, 4, 0)
                }
                setOnClickListener { pollingHz = hz; refreshPollChips() }
            }
            pollBtns.add(hz to btn)
            pollRow.addView(btn)
        }
        refreshPollChips()
        body.addView(pollRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = 10 })

        body.addView(View(ctx).apply {
            setBackgroundColor(Color.parseColor("#33FFFFFF"))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 2).apply { topMargin = 6; bottomMargin = 6 }
        })

        // 2. RECOIL & AUTO DRAG ENGINE (UP/DOWN + LEFT/RIGHT + SPEED + LIMIT + SET KEY)
        body.addView(sectionTitle("2. RECOIL & AUTO DRAG (AIM LOCK ONLY • 0ms)"))
        keyBindRow("Recoil / Drag Key (e.g. Mouse-L)", recoilKey) { recoilKey = it }
        val (recYSb, recYEd) = editableSliderRow(
            "Up / Down Recoil (-100 to +100)", -100, 100, recoilY,
            "0 = OFF • + = Drag UP • - = Drag DOWN"
        ) { recoilY = it }
        val (recXSb, recXEd) = editableSliderRow(
            "Left / Right Recoil (-100 to +100)", -100, 100, recoilX,
            "0 = OFF • + = Drag RIGHT • - = Drag LEFT"
        ) { recoilX = it }
        editableSliderRow(
            "Drag Speed (0 - 1500)", 0, 1500, recoilSpeed,
            "0 = OFF • Higher = Faster 0ms instant drag"
        ) { recoilSpeed = it }
        editableSliderRow(
            "Drag Limit (0 - 1500)", 0, 1500, recoilLimit,
            "0 = Continuous drag till key release • 1-1500 = Distance cap"
        ) { recoilLimit = it }

        val zeroBtn = TextView(ctx).apply {
            text = "RESET UP/DOWN & LEFT/RIGHT TO 0 (OFF)"
            setTextColor(Color.parseColor(accentHex)); textSize = 11f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            setPadding(18, 10, 18, 10)
            background = GradientDrawable().apply { setColor(Color.parseColor(chipHex)); cornerRadius = 16f }
            setOnClickListener {
                recoilY = 0; recYSb.progress = 100; recYEd.setText("0")
                recoilX = 0; recXSb.progress = 100; recXEd.setText("0")
            }
        }
        body.addView(zeroBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = 8 })

        scroll.addView(body)
        card.addView(scroll)

        val btnRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, 14, 0, 0) }
        btnRow.addView(TextView(ctx).apply {
            text = "CLOSE"; setTextColor(Color.WHITE); textSize = 12.5f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER; setPadding(0, 18, 0, 18)
            background = GradientDrawable().apply { setColor(Color.parseColor(chipHex)); cornerRadius = 22f }
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = 10 }
            setOnClickListener { onSensKey = null; onClose() }
        })
        btnRow.addView(TextView(ctx).apply {
            text = "SAVE & APPLY"; setTextColor(Color.WHITE); textSize = 12.5f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER; setPadding(0, 18, 0, 18)
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor(accentHex), Color.parseColor(deepHex))
            ).apply { cornerRadius = 22f }
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.3f)
            setOnClickListener {
                onSensKey = null
                OverlayPrefs.setSmoothSens(ctx, smoothVal)
                OverlayPrefs.setPollingRate(ctx, pollingHz)
                OverlayPrefs.setRecoilKey(ctx, recoilKey)
                OverlayPrefs.setRecoilStrength(ctx, recoilY)
                OverlayPrefs.setRecoilX(ctx, recoilX)
                OverlayPrefs.setRecoilSpeed(ctx, recoilSpeed)
                OverlayPrefs.setRecoilLimit(ctx, recoilLimit)
                onUpdated()
                Toast.makeText(ctx, "Sensitivity & Recoil Engine Saved!", Toast.LENGTH_SHORT).show()
                onClose()
            }
        })
        card.addView(btnRow)

        val maxH = (ctx.resources.displayMetrics.heightPixels * 0.88f).toInt()
        val cardW = (ctx.resources.displayMetrics.widthPixels * 0.84f).toInt().coerceIn(640, 860)
        root.addView(card, FrameLayout.LayoutParams(cardW, maxH, Gravity.CENTER))
        return root
    }
}
