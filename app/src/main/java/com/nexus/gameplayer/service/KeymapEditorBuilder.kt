package com.nexus.gameplayer.service

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.*
import android.widget.*

object KeymapEditorBuilder {
    fun build(ctx: Context, gamePkg: String, onClose: () -> Unit): FrameLayout {
        val nodes = OverlayPrefs.loadNodes(ctx, gamePkg)
        val viewMap = mutableMapOf<FrameLayout, KeyNode>()
        var selectedNode: FrameLayout? = null
        var configPopup: View? = null
        var addPopup: View? = null

        val root = object : FrameLayout(ctx) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                val sel = selectedNode
                if (sel != null && configPopup == null && addPopup == null && event.action == KeyEvent.ACTION_DOWN) {
                    if (event.keyCode == KeyEvent.KEYCODE_BACK) return super.dispatchKeyEvent(event)
                    val node = viewMap[sel]
                    if (node != null && node.kind != "JOYSTICK" && node.kind != "SCROLL") {
                        val k = KeyEvent.keyCodeToString(event.keyCode).removePrefix("KEYCODE_")
                        node.label = k
                        sel.findViewById<TextView>(101)?.text = k
                        return true
                    }
                }
                return super.dispatchKeyEvent(event)
            }
        }.apply {
            setBackgroundColor(Color.parseColor("#55000000"))
            isFocusable = true
            isFocusableInTouchMode = true
        }

        val hGuide = View(ctx).apply { setBackgroundColor(Color.parseColor("#AA00D2FF")); visibility = View.INVISIBLE }
        val vGuide = View(ctx).apply { setBackgroundColor(Color.parseColor("#AA00D2FF")); visibility = View.INVISIBLE }
        root.addView(hGuide, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, 2))
        root.addView(vGuide, FrameLayout.LayoutParams(2, FrameLayout.LayoutParams.MATCH_PARENT))

        fun updateGuides(fl: FrameLayout?) {
            if (fl == null) { hGuide.visibility = View.INVISIBLE; vGuide.visibility = View.INVISIBLE; return }
            hGuide.y = fl.y + fl.height / 2f
            vGuide.x = fl.x + fl.width / 2f
            hGuide.visibility = View.VISIBLE
            vGuide.visibility = View.VISIBLE
        }

        fun styleNode(fl: FrameLayout, selected: Boolean) {
            val tv = fl.findViewById<TextView>(101)
            val node = viewMap[fl] ?: return
            val bgHex = when (node.kind) {
                "VIEW" -> "#CC2563EB"
                "MACRO" -> "#CC7C3AED"
                "JOYSTICK" -> "#661A2230"
                else -> "#CC1A2230"
            }
            tv.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor(bgHex))
                setStroke(4, Color.parseColor(if (selected) "#FFB800" else "#00D2FF"))
            }
            if (node.kind == "JOYSTICK") {
                val sz = node.radius.coerceIn(140, 320)
                tv.layoutParams = FrameLayout.LayoutParams(sz, sz, Gravity.CENTER)
                fl.layoutParams = FrameLayout.LayoutParams(sz + 60, sz + 60)
            }
            fl.findViewById<View>(102).visibility = if (selected) View.VISIBLE else View.GONE
            fl.findViewById<View>(103).visibility = if (selected) View.VISIBLE else View.GONE
        }

        fun openNodeConfig(node: KeyNode, fl: FrameLayout, tv: TextView) {
            configPopup?.let { root.removeView(it) }
            val panel = NodeConfigPanel.build(ctx, node, onUpdated = {
                tv.text = if (node.kind == "JOYSTICK") "▲\n◀ ${node.label} ▶\n▼" else node.label
                styleNode(fl, selectedNode == fl)
            }) {
                configPopup?.let { root.removeView(it) }; configPopup = null; root.requestFocus()
            }
            configPopup = panel
            root.addView(panel, FrameLayout.LayoutParams(740, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        }

        fun addNodeView(node: KeyNode, autoSelect: Boolean = false) {
            val isJoy = node.kind == "JOYSTICK"
            val circleSize = if (isJoy) node.radius.coerceIn(140, 320) else 112
            val fl = FrameLayout(ctx).apply {
                layoutParams = FrameLayout.LayoutParams(circleSize + 60, circleSize + 60)
                x = node.x; y = node.y
            }
            val tv = TextView(ctx).apply {
                id = 101
                text = if (isJoy) "▲\n◀ ${node.label} ▶\n▼" else node.label
                gravity = Gravity.CENTER; setTextColor(Color.WHITE)
                textSize = if (isJoy) 12f else 11f; setTypeface(null, Typeface.BOLD)
                layoutParams = FrameLayout.LayoutParams(circleSize, circleSize, Gravity.CENTER)
            }
            val del = TextView(ctx).apply {
                id = 102; text = "✕"; gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 12f
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#EF4444")) }
                layoutParams = FrameLayout.LayoutParams(46, 46, Gravity.TOP or Gravity.START)
                elevation = 12f; visibility = View.GONE
                setOnClickListener {
                    nodes.remove(viewMap.remove(fl)); root.removeView(fl)
                    if (selectedNode == fl) { selectedNode = null; updateGuides(null) }
                }
            }
            val gear = TextView(ctx).apply {
                id = 103; text = "⚙"; gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 14f
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#F59E0B")) }
                layoutParams = FrameLayout.LayoutParams(46, 46, Gravity.TOP or Gravity.END)
                elevation = 12f; visibility = View.GONE
                setOnClickListener { openNodeConfig(node, fl, tv) }
            }
            fl.addView(tv); fl.addView(del); fl.addView(gear)
            viewMap[fl] = node
            styleNode(fl, false)

            var dx = 0f; var dy = 0f
            fl.setOnTouchListener { v, e ->
                when (e.action) {
                    MotionEvent.ACTION_DOWN -> {
                        selectedNode?.let { styleNode(it, false) }
                        selectedNode = fl; styleNode(fl, true)
                        updateGuides(fl); root.requestFocus()
                        dx = v.x - e.rawX; dy = v.y - e.rawY; true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        v.x = e.rawX + dx; v.y = e.rawY + dy
                        node.x = v.x; node.y = v.y
                        updateGuides(fl); true
                    }
                    MotionEvent.ACTION_UP -> { updateGuides(fl); true }
                    else -> false
                }
            }
            root.addView(fl)
            if (autoSelect) {
                selectedNode?.let { styleNode(it, false) }
                selectedNode = fl; styleNode(fl, true)
                fl.post { updateGuides(fl); root.requestFocus() }
            }
        }

        fun openAddComponentMenu() {
            addPopup?.let { root.removeView(it) }
            val box = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL; setPadding(24, 20, 24, 20)
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#F5141C2B")); setStroke(3, Color.parseColor("#3485FF")); cornerRadius = 28f
                }
            }
            box.addView(TextView(ctx).apply { text = "ADD COMPONENT"; setTextColor(Color.WHITE); textSize = 15f; setTypeface(null, Typeface.BOLD) })
            val items = listOf(
                Triple("👆", "Touch", "TOUCH"),
                Triple("⇄", "Swipe", "SWIPE"),
                Triple("🖱", "Mouse Scroll", "SCROLL"),
                Triple("⚡", "Macro", "MACRO"),
                Triple("✚", "Joystick", "JOYSTICK"),
                Triple("🎯", "FPS View", "VIEW"),
                Triple("👁", "Free Look", "LOOK"),
                Triple("☸", "Mouse Pick", "PICK")
            )
            items.chunked(4).forEach { rowItems ->
                val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, 14, 0, 0) }
                rowItems.forEach { (icon, title, kind) ->
                    val tile = LinearLayout(ctx).apply {
                        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(10, 18, 10, 18)
                        background = GradientDrawable().apply { setColor(Color.parseColor("#243045")); setStroke(2, Color.parseColor("#3B82F6")); cornerRadius = 18f }
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(6, 0, 6, 0) }
                        addView(TextView(ctx).apply { text = icon; textSize = 22f; gravity = Gravity.CENTER })
                        addView(TextView(ctx).apply { text = title; textSize = 10f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; setPadding(0, 6, 0, 0) })
                        setOnClickListener {
                            val defaultLbl = when (kind) {
                                "JOYSTICK" -> "WASD"
                                "VIEW" -> "R-Ctrl"
                                "SCROLL" -> "Scroll"
                                "MACRO" -> "Macro"
                                else -> "Empty"
                            }
                            val n = KeyNode(label = defaultLbl, x = 420f, y = 300f, kind = kind)
                            nodes.add(n); addNodeView(n, autoSelect = true)
                            addPopup?.let { root.removeView(it) }; addPopup = null
                        }
                    }
                    row.addView(tile)
                }
                box.addView(row)
            }
            addPopup = box
            root.addView(box, FrameLayout.LayoutParams(780, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        }

        val topBar = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL; setPadding(14, 10, 14, 10)
            background = GradientDrawable().apply { setColor(Color.parseColor("#EA202631")); setStroke(2, Color.parseColor("#3485FF")); cornerRadius = 26f }
        }
        fun barBtn(txt: String, col: String, click: () -> Unit) = TextView(ctx).apply {
            text = txt; setTextColor(Color.WHITE); textSize = 12f; setPadding(24, 14, 24, 14)
            background = GradientDrawable().apply { setColor(Color.parseColor(col)); cornerRadius = 18f }
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { setMargins(6, 0, 6, 0) }
            setOnClickListener { click() }
        }
        topBar.addView(barBtn("EXIT", "#475569") { onClose() })
        topBar.addView(barBtn("+ ADD", "#3485FF") { openAddComponentMenu() })
        topBar.addView(barBtn("SAVE", "#22C55E") {
            OverlayPrefs.saveNodes(ctx, gamePkg, nodes)
            Toast.makeText(ctx, "Keymap Saved!", Toast.LENGTH_SHORT).show()
            onClose()
        })
        root.addView(topBar, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply { topMargin = 20 })
        nodes.forEach { addNodeView(it) }
        return root
    }
}
