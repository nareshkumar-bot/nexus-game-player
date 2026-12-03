package com.nexus.gameplayer.service

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.*
import android.widget.*

object KeymapEditorBuilder {
    fun build(ctx: Context, gamePkg: String, onClose: () -> Unit): FrameLayout {
        val root = FrameLayout(ctx).apply { setBackgroundColor(Color.parseColor("#55000000")) }
        val nodes = OverlayPrefs.loadNodes(ctx, gamePkg)
        val viewMap = mutableMapOf<FrameLayout, KeyNode>()
        var selectedNode: FrameLayout? = null
        var configPopup: View? = null
        var addPopup: View? = null
        var keyCounter = nodes.size + 1

        val hGuide = View(ctx).apply { setBackgroundColor(Color.parseColor("#9900D2FF")); visibility = View.INVISIBLE }
        val vGuide = View(ctx).apply { setBackgroundColor(Color.parseColor("#9900D2FF")); visibility = View.INVISIBLE }
        root.addView(hGuide, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, 2))
        root.addView(vGuide, FrameLayout.LayoutParams(2, FrameLayout.LayoutParams.MATCH_PARENT))

        fun styleNode(fl: FrameLayout, selected: Boolean) {
            val tv = fl.findViewById<TextView>(101)
            val isView = viewMap[fl]?.kind == "VIEW"
            tv.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor(if (isView) "#CC2563EB" else "#CC1A2230"))
                setStroke(4, Color.parseColor(if (selected) "#FFB800" else "#00D2FF"))
            }
            fl.findViewById<View>(102).visibility = if (selected) View.VISIBLE else View.GONE
            fl.findViewById<View>(103).visibility = if (selected) View.VISIBLE else View.GONE
        }

        fun openNodeConfig(node: KeyNode, tv: TextView) {
            configPopup?.let { root.removeView(it) }
            val panel = NodeConfigPanel.build(ctx, node, onUpdated = { tv.text = node.label }) {
                configPopup?.let { root.removeView(it) }; configPopup = null
            }
            configPopup = panel
            root.addView(panel, FrameLayout.LayoutParams(720, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        }

        fun addNodeView(node: KeyNode) {
            val fl = FrameLayout(ctx).apply {
                layoutParams = FrameLayout.LayoutParams(190, 170)
                x = node.x; y = node.y
            }
            val tv = TextView(ctx).apply {
                id = 101; text = node.label; gravity = Gravity.CENTER
                setTextColor(Color.WHITE); textSize = 11f; setTypeface(null, Typeface.BOLD)
                layoutParams = FrameLayout.LayoutParams(112, 112, Gravity.CENTER)
            }
            val del = TextView(ctx).apply {
                id = 102; text = "✕"; gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 12f
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#EF4444")) }
                layoutParams = FrameLayout.LayoutParams(46, 46, Gravity.TOP or Gravity.START)
                elevation = 12f; visibility = View.GONE
                setOnClickListener {
                    nodes.remove(viewMap.remove(fl)); root.removeView(fl)
                    hGuide.visibility = View.INVISIBLE; vGuide.visibility = View.INVISIBLE
                }
            }
            val gear = TextView(ctx).apply {
                id = 103; text = "⚙"; gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 14f
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#F59E0B")) }
                layoutParams = FrameLayout.LayoutParams(46, 46, Gravity.TOP or Gravity.END)
                elevation = 12f; visibility = View.GONE
                setOnClickListener { openNodeConfig(node, tv) }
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
                        hGuide.y = v.y + v.height / 2f; vGuide.x = v.x + v.width / 2f
                        hGuide.visibility = View.VISIBLE; vGuide.visibility = View.VISIBLE
                        dx = v.x - e.rawX; dy = v.y - e.rawY; true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        v.x = e.rawX + dx; v.y = e.rawY + dy
                        node.x = v.x; node.y = v.y
                        hGuide.y = v.y + v.height / 2f; vGuide.x = v.x + v.width / 2f; true
                    }
                    MotionEvent.ACTION_UP -> {
                        hGuide.visibility = View.INVISIBLE; vGuide.visibility = View.INVISIBLE; true
                    }
                    else -> false
                }
            }
            root.addView(fl)
        }

        fun openAddComponentMenu() {
            addPopup?.let { root.removeView(it) }
            val box = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL; setPadding(24, 20, 24, 20)
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#F21A2232")); setStroke(3, Color.parseColor("#3485FF")); cornerRadius = 28f
                }
            }
            box.addView(TextView(ctx).apply { text = "ADD COMPONENT"; setTextColor(Color.WHITE); textSize = 14f; setTypeface(null, Typeface.BOLD) })
            val items = listOf(
                "Touch" to "TOUCH", "Swipe" to "SWIPE", "Mouse Scroll" to "SCROLL", "Macro" to "MACRO",
                "Joystick" to "JOYSTICK", "FPS View" to "VIEW", "Free Look" to "LOOK", "Mouse Pick" to "PICK"
            )
            items.chunked(4).forEach { rowItems ->
                val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, 12, 0, 0) }
                rowItems.forEach { (title, kind) ->
                    row.addView(TextView(ctx).apply {
                        text = title; gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 11f; setPadding(10, 22, 10, 22)
                        background = GradientDrawable().apply { setColor(Color.parseColor("#303A49")); cornerRadius = 18f }
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(6, 0, 6, 0) }
                        setOnClickListener {
                            val lbl = if (kind == "VIEW") "VIEW" else if (kind == "JOYSTICK") "WASD" else "K$keyCounter"
                            keyCounter++
                            val n = KeyNode(lbl, 420f, 320f, kind)
                            nodes.add(n); addNodeView(n)
                            addPopup?.let { root.removeView(it) }; addPopup = null
                        }
                    })
                }
                box.addView(row)
            }
            addPopup = box
            root.addView(box, FrameLayout.LayoutParams(760, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        }

        val topBar = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL; setPadding(14, 10, 14, 10)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#EA202631")); setStroke(2, Color.parseColor("#3485FF")); cornerRadius = 26f
            }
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
