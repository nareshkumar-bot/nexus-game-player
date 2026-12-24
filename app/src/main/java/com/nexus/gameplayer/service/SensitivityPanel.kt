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
        var hsKey = OverlayPrefs.getHsKey(ctx)
        var hsSpeed = OverlayPrefs.getHsSpeed(ctx)
        var hsLimit = OverlayPrefs.getHsLimit(ctx)
        var recoilKey = OverlayPrefs.getRecoilKey(ctx)
        var recoilVal = OverlayPrefs.getRecoilStrength(ctx)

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
            textSize = 15.5f
            setTypeface(null, Typeface.BOLD)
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
                setTextColor(Color.WHITE)
                textSize = 13f
                setTypeface(null, Typeface.BOLD)
                gravity = Gravity.CENTER
                inputType = if (minVal < 0) InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_SIGNED else InputType.TYPE_CLASS_NUMBER
                setPadding(16, 8, 16, 8)
                background = GradientDrawable().apply {
                    setColor(Color.parseColor(chipHex))
                    setStroke(2, Color.parseColor(accentHex))
                    cornerRadius = 16f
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

        // 1. ULTRA SMOOTH MOUSE ENGINE (0 - 200, Editable)
        body.addView(sectionTitle("1. ULTRA SMOOTH MOUSE ENGINE (0 - 200)"))
        editableSliderRow(
            "Smooth & Speed Boost", 0, 200, smoothVal,
            "Type number directly (0 = Raw, 100 = Pro, 200 = Hyper Smooth)"
        ) { smoothVal = it }

        body.addView(View(ctx).apply {
            setBackgroundColor(Color.parseColor("#33FFFFFF"))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 2).apply { topMargin = 6; bottomMargin = 6 }
        })

        // 2. AUTO HEADSHOT (VIEW LOCK ONLY + LONG-PRESS CONTINUOUS DRAG)
        body.addView(sectionTitle("2. AUTO HEADSHOT (AIM LOCK ONLY • LONG PRESS)"))
        keyBindRow("Headshot Key (e.g. Mouse-L)", hsKey) { hsKey = it }
        editableSliderRow("Drag Speed (0 - 1500)", 0, 1500, hsSpeed, "0 = OFF • Higher = faster smooth head drag") { hsSpeed = it }
        editableSliderRow("Drag Limit (0 - 1500)", 0, 1500, hsLimit, "0 = Continuous drag till key release • 1-1500 = Height cap") { hsLimit = it }

        body.addView(View(ctx).apply {
            setBackgroundColor(Color.parseColor("#33FFFFFF"))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 2).apply { topMargin = 6; bottomMargin = 6 }
        })

        // 3. RECOIL CONTROL (-100 TO +100, SEPARATE KEY, EDITABLE)
        body.addView(sectionTitle("3. RECOIL CONTROL (-100 DOWN / +100 UP)"))
        keyBindRow("Recoil Key", recoilKey) { recoilKey = it }
        val (recSb, recEd) = editableSliderRow(
            "Recoil Auto Drag (-100 to +100)", -100, 100, recoilVal,
            "0 = OFF • + = Upward drag • - = Downward drag"
        ) { recoilVal = it }

        val zeroBtn = TextView(ctx).apply {
            text = "SET RECOIL 0 (OFF)"; setTextColor(Color.parseColor(accentHex)); textSize = 11f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            setPadding(16, 8, 16, 8)
            background = GradientDrawable().apply { setColor(Color.parseColor(chipHex)); cornerRadius = 16f }
            setOnClickListener { recoilVal = 0; recSb.progress = 100; recEd.setText("0") }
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
                OverlayPrefs.setHsKey(ctx, hsKey)
                OverlayPrefs.setHsSpeed(ctx, hsSpeed)
                OverlayPrefs.setHsLimit(ctx, hsLimit)
                OverlayPrefs.setRecoilKey(ctx, recoilKey)
                OverlayPrefs.setRecoilStrength(ctx, recoilVal)
                onUpdated()
                Toast.makeText(ctx, "Sensitivity Pro Saved!", Toast.LENGTH_SHORT).show()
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
