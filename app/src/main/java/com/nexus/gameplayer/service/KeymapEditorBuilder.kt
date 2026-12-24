package com.nexus.gameplayer.service

import android.content.Context
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.view.*
import android.widget.*

object KeymapEditorBuilder {
    @Volatile var onExternalKey: ((String) -> Unit)? = null

    fun build(ctx: Context, gamePkg: String, onClose: () -> Unit): FrameLayout {
        val isFire = OverlayPrefs.isFireMode(ctx)
        val nodes = OverlayPrefs.loadNodes(ctx, gamePkg)
        val viewMap = mutableMapOf<FrameLayout, KeyNode>()
        val swipeEndMap = mutableMapOf<FrameLayout, View>()
        var selectedNode: FrameLayout? = null
        var configPopup: View? = null
        var addPopup: View? = null
        var toastBanner: View? = null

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
        }.apply {
            setBackgroundColor(Color.parseColor("#38041624"))
            isFocusable = true
            isFocusableInTouchMode = true
        }

        // Translucent Water-Glass Toast Banner (matches screenshot bottom pill)
        fun showWaterToast(msg: String) {
            toastBanner?.let { runCatching { root.removeView(it) } }
            val pill = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(30, 18, 34, 18)
                elevation = 14f
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(Color.parseColor("#994EAAD0"), Color.parseColor("#A6123B59"))
                ).apply {
                    setStroke(3, Color.parseColor("#CCF0FCFF"))
                    cornerRadius = 46f
                }
                alpha = 0f
            }
            pill.addView(TextView(ctx).apply {
                text = "N"
                textSize = 12f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                background = GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    intArrayOf(Color.parseColor("#28EAFF"), Color.parseColor("#1A78FF"))
                ).apply { cornerRadius = 16f }
                layoutParams = LinearLayout.LayoutParams(48, 48).apply { marginEnd = 18 }
            })
            pill.addView(TextView(ctx).apply {
                text = msg
                setTextColor(Color.WHITE)
                textSize = 13.5f
                setTypeface(null, Typeface.BOLD)
            })
            toastBanner = pill
            root.addView(
                pill,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                ).apply { bottomMargin = 48 }
            )
            pill.animate().alpha(1f).setDuration(200L).start()
            pill.postDelayed({
                pill.animate().alpha(0f).setDuration(300L).withEndAction {
                    runCatching { root.removeView(pill) }
                    if (toastBanner === pill) toastBanner = null
                }.start()
            }, 2200L)
        }

        val hGuide = View(ctx).apply { setBackgroundColor(Color.parseColor("#AA20E3FF")); visibility = View.INVISIBLE }
        val vGuide = View(ctx).apply { setBackgroundColor(Color.parseColor("#AA20E3FF")); visibility = View.INVISIBLE }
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
            tv.tag = selected
            tv.background = null
            if (node.kind == "JOYSTICK") {
                val sz = node.radius.coerceIn(140, 320)
                tv.layoutParams = FrameLayout.LayoutParams(sz, sz, Gravity.CENTER)
                fl.layoutParams = FrameLayout.LayoutParams(sz + 50, sz + 50)
            }
            fl.findViewById<View>(102).visibility = if (selected) View.VISIBLE else View.GONE
            fl.findViewById<View>(103).visibility = if (selected) View.VISIBLE else View.GONE
            val kmAlpha = ctx.getSharedPreferences("nexus_settings", Context.MODE_PRIVATE).getInt("keymap_alpha", 80) / 100f
            tv.alpha = kmAlpha.coerceIn(0.20f, 1f)
            tv.invalidate()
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
            val circleSize = if (isJoy) node.radius.coerceIn(140, 320) else 88
            val fl = FrameLayout(ctx).apply {
                layoutParams = FrameLayout.LayoutParams(circleSize + 50, circleSize + 50)
                x = node.x; y = node.y
            }

            val tv = object : TextView(ctx) {
                private val fillP = Paint(Paint.ANTI_ALIAS_FLAG)
                private val rimP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
                private val glowP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
                private val shineP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeCap = Paint.Cap.ROUND
                    color = Color.argb(215, 255, 255, 255)
                }
                private val dotP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
                private val innerP = Paint(Paint.ANTI_ALIAS_FLAG)
                private val arrowP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    color = Color.parseColor(if (isFire) "#FFC145" else "#2BE8FF")
                }
                private val arcRect = RectF()

                override fun onDraw(canvas: Canvas) {
                    val cx = width / 2f
                    val cy = height / 2f
                    val r = (minOf(width, height) / 2f) - 4f
                    if (r <= 2f) { super.onDraw(canvas); return }
                    val isSel = (tag as? Boolean) == true

                    val tintMid = when (node.kind) {
                        "VIEW" -> Color.parseColor("#5C58C8FF")
                        "MACRO" -> Color.parseColor("#5C38BDF8")
                        "SWIPE" -> Color.parseColor("#660EA5E9")
                        "JOYSTICK" -> Color.parseColor("#4A5CE4FF")
                        else -> Color.parseColor("#4F5EDBFF")
                    }
                    val tintEdge = when (node.kind) {
                        "VIEW" -> Color.parseColor("#B832B8FF")
                        "MACRO" -> Color.parseColor("#AD20E3FF")
                        "SWIPE" -> Color.parseColor("#B80284C7")
                        "JOYSTICK" -> Color.parseColor("#9E2CE2FF")
                        else -> Color.parseColor("#A638D4FF")
                    }

                    // 1. Translucent Water Bubble Interior
                    fillP.shader = RadialGradient(
                        cx - r * 0.22f, cy - r * 0.22f, r * 1.12f,
                        if (isFire) intArrayOf(Color.parseColor("#33FFE08A"), Color.parseColor("#66FF7A1A"), Color.parseColor("#B3D93800")) else intArrayOf(Color.parseColor("#26FFFFFF"), tintMid, tintEdge),
                        floatArrayOf(0f, 0.62f, 1f),
                        Shader.TileMode.CLAMP
                    )
                    canvas.drawCircle(cx, cy, r, fillP)

                    // 2. Soft Outer Glow + Crisp Crystal Rim
                    glowP.strokeWidth = if (isSel) 5f else 3f
                    glowP.color = if (isSel) Color.parseColor("#B3FFD65A") else Color.parseColor("#6620E3FF")
                    canvas.drawCircle(cx, cy, r - 1f, glowP)

                    rimP.strokeWidth = if (isSel) 3.2f else 2.2f
                    rimP.color = if (isSel) Color.parseColor("#FFFDE047") else Color.parseColor(if (isFire) "#E6FFD57A" else "#E6D8FAFF")
                    canvas.drawCircle(cx, cy, r - 1.5f, rimP)

                    // 3. Glossy Top-Left Specular Arc + Droplet Shine
                    shineP.strokeWidth = (r * 0.085f).coerceIn(2f, 5.5f)
                    val sr = r * 0.76f
                    arcRect.set(cx - sr, cy - sr, cx + sr, cy + sr)
                    canvas.drawArc(arcRect, 208f, 44f, false, shineP)
                    dotP.alpha = 215
                    canvas.drawCircle(cx - r * 0.42f, cy - r * 0.44f, (r * 0.11f).coerceIn(2.5f, 7f), dotP)
                    dotP.alpha = 130
                    canvas.drawCircle(cx + r * 0.40f, cy + r * 0.42f, (r * 0.07f).coerceIn(1.8f, 4.5f), dotP)

                    // 4. Water-Bubble WASD Joystick Inner Ring + 4 Aqua Arrows + Micro Droplets
                    if (isJoy) {
                        val ir = r * 0.43f
                        innerP.shader = RadialGradient(
                            cx - ir * 0.25f, cy - ir * 0.25f, ir * 1.1f,
                            intArrayOf(Color.parseColor("#44FFFFFF"), Color.parseColor("#5520D6FF"), Color.parseColor("#881A8CFF")),
                            floatArrayOf(0f, 0.65f, 1f),
                            Shader.TileMode.CLAMP
                        )
                        canvas.drawCircle(cx, cy, ir, innerP)
                        rimP.strokeWidth = 2f
                        rimP.color = Color.parseColor("#CCF0FCFF")
                        canvas.drawCircle(cx, cy, ir, rimP)

                        val a = r * 0.14f
                        val d = r * 0.72f
                        fun tri(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) {
                            val pt = Path().apply { moveTo(x1, y1); lineTo(x2, y2); lineTo(x3, y3); close() }
                            canvas.drawPath(pt, arrowP)
                        }
                        tri(cx, cy - d - a, cx - a * 0.9f, cy - d + a * 0.55f, cx + a * 0.9f, cy - d + a * 0.55f)
                        tri(cx, cy + d + a, cx - a * 0.9f, cy + d - a * 0.55f, cx + a * 0.9f, cy + d - a * 0.55f)
                        tri(cx - d - a, cy, cx - d + a * 0.55f, cy - a * 0.9f, cx - d + a * 0.55f, cy + a * 0.9f)
                        tri(cx + d + a, cy, cx + d - a * 0.55f, cy - a * 0.9f, cx + d - a * 0.55f, cy + a * 0.9f)

                        // 4 corner glossy droplets inside joystick bubble
                        dotP.alpha = 180
                        val dd = r * 0.52f
                        val dr = (r * 0.045f).coerceIn(2.5f, 5f)
                        canvas.drawCircle(cx - dd, cy - dd, dr, dotP)
                        canvas.drawCircle(cx + dd, cy - dd, dr, dotP)
                        canvas.drawCircle(cx - dd, cy + dd, dr, dotP)
                        canvas.drawCircle(cx + dd, cy + dd, dr, dotP)
                    }
                    super.onDraw(canvas)
                }
            }.apply {
                id = 101
                text = if (isJoy) node.label else nodeText(node)
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
                setShadowLayer(4f, 0f, 1.5f, Color.parseColor("#AA031526"))
                textSize = if (isJoy) 12.5f else 10.5f
                setTypeface(null, Typeface.BOLD)
                layoutParams = FrameLayout.LayoutParams(circleSize, circleSize, Gravity.CENTER)
            }

            val del = TextView(ctx).apply {
                id = 102; text = "✕"; gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 11f
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#E6EF4444"))
                    setStroke(2, Color.WHITE)
                }
                layoutParams = FrameLayout.LayoutParams(38, 38, Gravity.TOP or Gravity.START); elevation = 12f; visibility = View.GONE
                setOnClickListener {
                    swipeEndMap.remove(fl)?.let { root.removeView(it) }
                    nodes.remove(viewMap.remove(fl)); root.removeView(fl)
                    if (selectedNode == fl) { selectedNode = null; updateGuides(null) }
                }
            }
            val gear = TextView(ctx).apply {
                id = 103; text = "⚙"; gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 12f
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#E61A78FF"))
                    setStroke(2, Color.parseColor("#CCF0FCFF"))
                }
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

            // 2nd End point for SWIPE (matching water bubble)
            if (node.kind == "SWIPE") {
                val endDot = TextView(ctx).apply {
                    text = "END"; gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 9f; setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.parseColor("#9920D6FF"))
                        setStroke(3, Color.parseColor("#E6E0FAFF"))
                    }
                    layoutParams = FrameLayout.LayoutParams(74, 74); x = node.endX; y = node.endY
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
                orientation = LinearLayout.VERTICAL; setPadding(24, 20, 24, 22)
                elevation = 16f
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(Color.parseColor("#E60D3856"), Color.parseColor("#EC071E30"), Color.parseColor("#F004121F"))
                ).apply {
                    setStroke(3, Color.parseColor("#CC20E3FF"))
                    cornerRadius = 38f
                }
            }
            val hdr = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            hdr.addView(TextView(ctx).apply {
                text = "ADD COMPONENT"; setTextColor(Color.parseColor("#E0F7FF")); textSize = 14f; setTypeface(null, Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            hdr.addView(TextView(ctx).apply {
                text = "✕"; setTextColor(Color.parseColor("#B8ECFF")); textSize = 16f; setPadding(16, 4, 16, 4)
                setOnClickListener { addPopup?.let { root.removeView(it) }; addPopup = null }
            })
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
                        background = GradientDrawable().apply {
                            setColor(Color.parseColor("#384CB8E8"))
                            setStroke(2, Color.parseColor("#888CEBFF"))
                            cornerRadius = 24f
                        }
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(6, 0, 6, 0) }
                        addView(TextView(ctx).apply { text = icon; textSize = 20f; setTextColor(Color.parseColor("#5EF0FF")); gravity = Gravity.CENTER })
                        addView(TextView(ctx).apply { text = title; textSize = 10f; setTextColor(Color.WHITE); setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER; setPadding(0, 4, 0, 0) })
                        setOnClickListener {
                            if (kind == "VIEW" && nodes.any { it.kind == "VIEW" }) {
                                showWaterToast("Only 1 FPS View allowed!")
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

        // Translucent Water-Glass Movable Top Bar (EXIT / + ADD / SAVE)
        val topBar = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(18, 11, 18, 11)
            elevation = 16f
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                if (isFire) intArrayOf(Color.parseColor("#99B84614"), Color.parseColor("#B3381104")) else intArrayOf(Color.parseColor("#8C6AD4F5"), Color.parseColor("#A6123C59"))
            ).apply {
                setStroke(3, Color.parseColor("#E6C8F8FF"))
                cornerRadius = 46f
            }
        }
        val dragHandle = TextView(ctx).apply {
            text = "⋮⋮"; setTextColor(Color.parseColor("#CCF0FCFF")); textSize = 16f; setPadding(10, 0, 14, 0)
        }
        var bdx = 0f; var bdy = 0f
        dragHandle.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { bdx = topBar.x - e.rawX; bdy = topBar.y - e.rawY; true }
                MotionEvent.ACTION_MOVE -> { topBar.x = e.rawX + bdx; topBar.y = e.rawY + bdy; true }
                else -> true
            }
        }
        fun barBtn(txt: String, colTop: String, colBot: String, click: () -> Unit) = TextView(ctx).apply {
            text = txt; setTextColor(Color.WHITE); textSize = 11.5f; setTypeface(null, Typeface.BOLD); setPadding(26, 12, 26, 12)
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor(colTop), Color.parseColor(colBot))
            ).apply {
                setStroke(2, Color.parseColor("#99E6FAFF"))
                cornerRadius = 24f
            }
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { setMargins(6, 0, 6, 0) }
            setOnClickListener { click() }
        }
        topBar.addView(dragHandle)
        topBar.addView(barBtn("EXIT", "#B34B6075", "#CC2E3D4F") { onExternalKey = null; NodeConfigPanel.onConfigKey = null; onClose() })
        topBar.addView(barBtn("+ ADD", "#E638C8FF", "#F01E7BFF") { openAddComponentMenu() })
        topBar.addView(barBtn("SAVE", "#E62EE6A8", "#F016A34A") {
            OverlayPrefs.saveNodes(ctx, gamePkg, nodes)
            Toast.makeText(ctx, "Keymap Saved!", Toast.LENGTH_SHORT).show()
            onExternalKey = null; NodeConfigPanel.onConfigKey = null; onClose()
        })
        root.addView(
            topBar,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply { topMargin = 18 }
        )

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
                    showWaterToast("Tap Button Added! Press a key to bind.")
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
