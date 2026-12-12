package com.nexus.gameplayer.service

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.*
import android.widget.*

object KeymapEditorBuilder {
    @Volatile var onExternalKey: ((String) -> Unit)? = null
    fun build(ctx: Context, gamePkg: String, onClose: () -> Unit): FrameLayout {
        val nodes = OverlayPrefs.loadNodes(ctx, gamePkg)
        val viewMap = mutableMapOf<FrameLayout, KeyNode>()
        val swipeEndMap = mutableMapOf<FrameLayout, View>()
        var selectedNode: FrameLayout? = null
        var configPopup: View? = null
        var addPopup: View? = null
        onExternalKey = { k ->
            val sel = selectedNode
            if (sel != null && configPopup == null && addPopup == null) {
                val node = viewMap[sel]
                if (node != null && node.kind != "JOYSTICK" && node.kind != "SCROLL") {
                    node.label = k
                    sel.findViewById<TextView>(101)?.text = if (node.kind == "VIEW") "🎯\n$k" else k
                }
            }
        }

        val root = object : FrameLayout(ctx) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                val sel = selectedNode
                if (sel != null && configPopup == null && addPopup == null && event.action == KeyEvent.ACTION_DOWN) {
                    if (event.keyCode == KeyEvent.KEYCODE_BACK) return super.dispatchKeyEvent(event)
                    val node = viewMap[sel]
                    if (node != null && node.kind != "JOYSTICK" && node.kind != "SCROLL") {
                        val k = KeyEvent.keyCodeToString(event.keyCode).removePrefix("KEYCODE_")
                        node.label = k
                        sel.findViewById<TextView>(101)?.text = if (node.kind == "VIEW") "🎯\n$k" else k
                        return true
                    }
                }
                return super.dispatchKeyEvent(event)
            }
        }.apply { setBackgroundColor(Color.parseColor("#55000000")); isFocusable = true; isFocusableInTouchMode = true }

        val hGuide = View(ctx).apply { setBackgroundColor(Color.parseColor("#AA00D2FF")); visibility = View.INVISIBLE }
        val vGuide = View(ctx).apply { setBackgroundColor(Color.parseColor("#AA00D2FF")); visibility = View.INVISIBLE }
        root.addView(hGuide, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, 2))
        root.addView(vGuide, FrameLayout.LayoutParams(2, FrameLayout.LayoutParams.MATCH_PARENT))

        fun updateGuides(fl: FrameLayout?) {
            if (fl == null) { hGuide.visibility = View.INVISIBLE; vGuide.visibility = View.INVISIBLE; return }
            hGuide.y = fl.y + fl.height / 2f; vGuide.x = fl.x + fl.width / 2f
            hGuide.visibility = View.VISIBLE; vGuide.visibility = View.VISIBLE
        }

        fun nodeText(n: KeyNode) = when (n.kind) {
            "JOYSTICK" -> n.label
            "VIEW" -> "⌖\n${n.label}"
            else -> n.label
        }

        fun styleNode(fl: FrameLayout, selected: Boolean) {
            val tv = fl.findViewById<TextView>(101)
            val node = viewMap[fl] ?: return
            val bgHex = when (node.kind) {
                "VIEW" -> "#E67C3AED"
                "MACRO" -> "#CC9333EA"
                "SWIPE" -> "#CC0284C7"
                "JOYSTICK" -> "#661A2230"
                else -> "#CC1A2230"
            }
            tv.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL; setColor(Color.parseColor(bgHex))
                setStroke(3, Color.parseColor(if (selected) "#FFB800" else "#00D2FF"))
            }
            if (node.kind == "JOYSTICK") {
                val sz = node.radius.coerceIn(140, 320)
                tv.layoutParams = FrameLayout.LayoutParams(sz, sz, Gravity.CENTER)
                fl.layoutParams = FrameLayout.LayoutParams(sz + 50, sz + 50)
            }
            fl.findViewById<View>(102).visibility = if (selected) View.VISIBLE else View.GONE
            fl.findViewById<View>(103).visibility = if (selected) View.VISIBLE else View.GONE
            val kmAlpha = ctx.getSharedPreferences("nexus_settings", Context.MODE_PRIVATE).getInt("keymap_alpha", 80) / 100f
            tv.alpha = kmAlpha.coerceIn(0.15f, 1f)
        }

        fun openNodeConfig(node: KeyNode, fl: FrameLayout, tv: TextView) {
            configPopup?.let { root.removeView(it) }
            val panel = NodeConfigPanel.build(ctx, node, onUpdated = { tv.text = nodeText(node); styleNode(fl, selectedNode == fl) }) {
                configPopup?.let { root.removeView(it) }; configPopup = null; root.requestFocus()
            }
            configPopup = panel
            root.addView(panel, FrameLayout.LayoutParams(720, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        }

        fun addNodeView(node: KeyNode, autoSelect: Boolean = false) {
            val isJoy = node.kind == "JOYSTICK"
            val circleSize = if (isJoy) node.radius.coerceIn(140, 320) else 84
            val fl = FrameLayout(ctx).apply { layoutParams = FrameLayout.LayoutParams(circleSize + 50, circleSize + 50); x = node.x; y = node.y }
            val tv = object : TextView(ctx) {
                private val ringP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 4f }
                private val innerP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.parseColor("#3300D2FF") }
                private val arrowP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.parseColor("#00D2FF") }
                override fun onDraw(canvas: Canvas) {
                    if (isJoy) {
                        val cx = width / 2f; val cy = height / 2f; val r = (minOf(width, height) / 2f) - 6f
                        ringP.color = Color.parseColor("#6600D2FF")
                        canvas.drawCircle(cx, cy, r * 0.44f, innerP)
                        canvas.drawCircle(cx, cy, r * 0.44f, ringP)
                        val a = r * 0.16f; val d = r * 0.74f
                        fun tri(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) {
                            val pt = Path().apply { moveTo(x1, y1); lineTo(x2, y2); lineTo(x3, y3); close() }
                            canvas.drawPath(pt, arrowP)
                        }
                        tri(cx, cy - d - a, cx - a, cy - d + a * 0.6f, cx + a, cy - d + a * 0.6f)
                        tri(cx, cy + d + a, cx - a, cy + d - a * 0.6f, cx + a, cy + d - a * 0.6f)
                        tri(cx - d - a, cy, cx - d + a * 0.6f, cy - a, cx - d + a * 0.6f, cy + a)
                        tri(cx + d + a, cy, cx + d - a * 0.6f, cy - a, cx + d - a * 0.6f, cy + a)
                    }
                    super.onDraw(canvas)
                }
            }.apply {
                id = 101; text = if (isJoy) node.label else nodeText(node); gravity = Gravity.CENTER; setTextColor(Color.WHITE)
                textSize = if (isJoy) 12f else 10f; setTypeface(null, Typeface.BOLD)
                layoutParams = FrameLayout.LayoutParams(circleSize, circleSize, Gravity.CENTER)
            }
            val del = TextView(ctx).apply {
                id = 102; text = "✕"; gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 11f
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#EF4444")) }
                layoutParams = FrameLayout.LayoutParams(38, 38, Gravity.TOP or Gravity.START); elevation = 12f; visibility = View.GONE
                setOnClickListener {
                    swipeEndMap.remove(fl)?.let { root.removeView(it) }
                    nodes.remove(viewMap.remove(fl)); root.removeView(fl)
                    if (selectedNode == fl) { selectedNode = null; updateGuides(null) }
                }
            }
            val gear = TextView(ctx).apply {
                id = 103; text = "⚙"; gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 12f
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#F59E0B")) }
                layoutParams = FrameLayout.LayoutParams(38, 38, Gravity.TOP or Gravity.END); elevation = 12f; visibility = View.GONE
                setOnClickListener { openNodeConfig(node, fl, tv) }
            }
            fl.addView(tv); fl.addView(del); fl.addView(gear)
            viewMap[fl] = node; styleNode(fl, false)

            var dx = 0f; var dy = 0f
            fl.setOnTouchListener { v, e ->
                when (e.action) {
                    MotionEvent.ACTION_DOWN -> {
                        selectedNode?.let { styleNode(it, false) }
                        selectedNode = fl; styleNode(fl, true); updateGuides(fl); root.requestFocus()
                        dx = v.x - e.rawX; dy = v.y - e.rawY; true
                    }
                    MotionEvent.ACTION_MOVE -> { v.x = e.rawX + dx; v.y = e.rawY + dy; node.x = v.x; node.y = v.y; updateGuides(fl); true }
                    MotionEvent.ACTION_UP -> { updateGuides(fl); true }
                    else -> false
                }
            }
            root.addView(fl)

            // 2nd End point for SWIPE
            if (node.kind == "SWIPE") {
                val endDot = TextView(ctx).apply {
                    text = "END"; gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 9f; setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#CC0EA5E9")); setStroke(3, Color.WHITE) }
                    layoutParams = FrameLayout.LayoutParams(72, 72); x = node.endX; y = node.endY
                }
                var ex = 0f; var ey = 0f
                endDot.setOnTouchListener { v, e ->
                    when (e.action) {
                        MotionEvent.ACTION_DOWN -> { ex = v.x - e.rawX; ey = v.y - e.rawY; true }
                        MotionEvent.ACTION_MOVE -> { v.x = e.rawX + ex; v.y = e.rawY + ey; node.endX = v.x; node.endY = v.y; true }
                        else -> true
                    }
                }
                swipeEndMap[fl] = endDot; root.addView(endDot)
            }

            if (autoSelect) {
                selectedNode?.let { styleNode(it, false) }
                selectedNode = fl; styleNode(fl, true); fl.post { updateGuides(fl); root.requestFocus() }
            }
        }

        fun openAddComponentMenu() {
            addPopup?.let { root.removeView(it) }
            val box = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL; setPadding(22, 18, 22, 20)
                background = GradientDrawable().apply { setColor(Color.parseColor("#F5141C2B")); setStroke(3, Color.parseColor("#3485FF")); cornerRadius = 28f }
            }
            val hdr = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            hdr.addView(TextView(ctx).apply { text = "ADD COMPONENT"; setTextColor(Color.WHITE); textSize = 14f; setTypeface(null, Typeface.BOLD); layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f) })
            hdr.addView(TextView(ctx).apply { text = "✕"; setTextColor(Color.WHITE); textSize = 16f; setPadding(16, 4, 16, 4); setOnClickListener { addPopup?.let { root.removeView(it) }; addPopup = null } })
            var pdx = 0f; var pdy = 0f
            hdr.setOnTouchListener { _, e ->
                when (e.action) {
                    MotionEvent.ACTION_DOWN -> { pdx = box.x - e.rawX; pdy = box.y - e.rawY; true }
                    MotionEvent.ACTION_MOVE -> { box.x = e.rawX + pdx; box.y = e.rawY + pdy; true }
                    else -> false
                }
            }
            box.addView(hdr)
            val items = listOf(
                Triple("◎", "Tap", "TOUCH"), Triple("⇄", "Swipe", "SWIPE"), Triple("⇕", "Scroll", "SCROLL"), Triple("⚡", "Macro", "MACRO"),
                Triple("⊕", "Joystick", "JOYSTICK"), Triple("⌖", "Aim Lock", "VIEW"), Triple("◉", "Free Look", "LOOK"), Triple("❖", "Pick", "PICK")
            )
            items.chunked(4).forEach { rowItems ->
                val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, 12, 0, 0) }
                rowItems.forEach { (icon, title, kind) ->
                    val tile = LinearLayout(ctx).apply {
                        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(8, 14, 8, 14)
                        background = GradientDrawable().apply { setColor(Color.parseColor("#243045")); setStroke(2, Color.parseColor("#3B82F6")); cornerRadius = 16f }
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(5, 0, 5, 0) }
                        addView(TextView(ctx).apply { text = icon; textSize = 20f; gravity = Gravity.CENTER })
                        addView(TextView(ctx).apply { text = title; textSize = 10f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; setPadding(0, 4, 0, 0) })
                        setOnClickListener {
                            if (kind == "VIEW" && nodes.any { it.kind == "VIEW" }) {
                                Toast.makeText(ctx, "Only 1 FPS View allowed!", Toast.LENGTH_SHORT).show()
                                return@setOnClickListener
                            }
                            val lbl = when (kind) { "JOYSTICK" -> "WASD"; "VIEW" -> "R-Ctrl"; "SCROLL" -> "Scroll"; "MACRO" -> "Macro"; else -> "Empty" }
                            val n = KeyNode(label = lbl, x = 420f, y = 280f, kind = kind, endX = 560f, endY = 280f)
                            nodes.add(n); addNodeView(n, autoSelect = true)
                            addPopup?.let { root.removeView(it) }; addPopup = null
                        }
                    }
                    row.addView(tile)
                }
                box.addView(row)
            }
            addPopup = box
            root.addView(box, FrameLayout.LayoutParams(740, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        }

        // Sleek Movable Top Bar
        val topBar = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(16, 10, 16, 10)
            background = GradientDrawable().apply { setColor(Color.parseColor("#F0181E29")); setStroke(3, Color.parseColor("#00D2FF")); cornerRadius = 32f }
        }
        val dragHandle = TextView(ctx).apply { text = "⋮⋮"; setTextColor(Color.parseColor("#00D2FF")); textSize = 15f; setPadding(8, 0, 14, 0) }
        var bdx = 0f; var bdy = 0f
        dragHandle.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { bdx = topBar.x - e.rawX; bdy = topBar.y - e.rawY; true }
                MotionEvent.ACTION_MOVE -> { topBar.x = e.rawX + bdx; topBar.y = e.rawY + bdy; true }
                else -> true
            }
        }
        fun barBtn(txt: String, col: String, click: () -> Unit) = TextView(ctx).apply {
            text = txt; setTextColor(Color.WHITE); textSize = 11f; setTypeface(null, Typeface.BOLD); setPadding(22, 12, 22, 12)
            background = GradientDrawable().apply { setColor(Color.parseColor(col)); cornerRadius = 20f }
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { setMargins(5, 0, 5, 0) }
            setOnClickListener { click() }
        }
        topBar.addView(dragHandle)
        topBar.addView(barBtn("EXIT", "#475569") { { onExternalKey = null; NodeConfigPanel.onConfigKey = null; onClose() }() })
        topBar.addView(barBtn("+ ADD", "#3485FF") { openAddComponentMenu() })
        topBar.addView(barBtn("SAVE", "#22C55E") { OverlayPrefs.saveNodes(ctx, gamePkg, nodes); Toast.makeText(ctx, "Keymap Saved!", Toast.LENGTH_SHORT).show(); { onExternalKey = null; NodeConfigPanel.onConfigKey = null; onClose() }() })
        root.addView(topBar, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply { topMargin = 18 })
        var lastBgTapMs = 0L; var lastBgX = 0f; var lastBgY = 0f
        root.setOnTouchListener { _, e ->
            if (e.action == MotionEvent.ACTION_DOWN && configPopup == null && addPopup == null) {
                val now = System.currentTimeMillis()
                val dist = kotlin.math.hypot((e.x - lastBgX).toDouble(), (e.y - lastBgY).toDouble())
                if (now - lastBgTapMs < 350L && dist < 85.0) {
                    lastBgTapMs = 0L
                    val n = KeyNode("Empty", (e.x - 67f).coerceAtLeast(0f), (e.y - 67f).coerceAtLeast(0f), "TOUCH")
                    nodes.add(n)
                    addNodeView(n, autoSelect = true)
                    Toast.makeText(ctx, "Tap Button Added! Press a key to bind.", Toast.LENGTH_SHORT).show()
                } else {
                    lastBgTapMs = now; lastBgX = e.x; lastBgY = e.y
                    selectedNode?.let { styleNode(it, false) }; selectedNode = null; updateGuides(null)
                }
            }
            true
        }
        nodes.forEach { addNodeView(it) }
        return root
    }
}
