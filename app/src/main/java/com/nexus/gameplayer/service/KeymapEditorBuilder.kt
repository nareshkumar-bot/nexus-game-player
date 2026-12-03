package com.nexus.gameplayer.service

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.*
import android.widget.*
import com.nexus.gameplayer.adb.InputInjector

object KeymapEditorBuilder {
    fun build(ctx: Context, gamePkg: String, onClose: () -> Unit): FrameLayout {
        val root = FrameLayout(ctx).apply { setBackgroundColor(Color.parseColor("#4C000000")) }
        
        // Load configurations
        val nodes = OverlayPrefs.loadNodes(ctx, gamePkg)
        val viewMap = mutableMapOf<FrameLayout, KeyNode>()
        var selectedNode: FrameLayout? = null
        var keyCounter = nodes.size + 1

        val hGuideline = View(ctx).apply {
            setBackgroundColor(Color.parseColor("#66FFB800"))
            visibility = View.INVISIBLE
        }
        val vGuideline = View(ctx).apply {
            setBackgroundColor(Color.parseColor("#66FFB800"))
            visibility = View.INVISIBLE
        }
        root.addView(hGuideline, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, 2))
        root.addView(vGuideline, FrameLayout.LayoutParams(2, FrameLayout.LayoutParams.MATCH_PARENT))

        fun styleNode(fl: FrameLayout, selected: Boolean) {
            val tv = fl.findViewById<TextView>(101)
            tv.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor(if (selected) "#EB1A2230" else "#A11A2230"))
                setStroke(4, Color.parseColor(if (selected) "#FFB800" else "#00D2FF"))
            }
            fl.findViewById<ImageView>(102).visibility = if (selected) View.VISIBLE else View.GONE
            fl.findViewById<ImageView>(103).visibility = if (selected) View.VISIBLE else View.GONE
        }

        fun showGuides(x: Float, y: Float, fl: FrameLayout) {
            hGuideline.y = y + fl.height / 2f
            hGuideline.visibility = View.VISIBLE
            vGuideline.x = x + fl.width / 2f
            vGuideline.visibility = View.VISIBLE
        }

        fun hideGuides() {
            hGuideline.visibility = View.INVISIBLE
            vGuideline.visibility = View.INVISIBLE
        }

        fun addNodeView(node: KeyNode) {
            val fl = FrameLayout(ctx).apply {
                layoutParams = FrameLayout.LayoutParams(160, 160)
                x = node.x
                y = node.y
            }

            val tv = TextView(ctx).apply {
                id = 101
                text = node.label
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
                textSize = 11f
                layoutParams = FrameLayout.LayoutParams(110, 110, Gravity.CENTER)
            }

            // Remove/Delete Key node Indicator
            val del = ImageView(ctx).apply {
                id = 102
                setImageResource(android.R.drawable.ic_menu_close_clear_cancel)
                setColorFilter(Color.parseColor("#EF4444"))
                layoutParams = FrameLayout.LayoutParams(40, 40, Gravity.TOP or Gravity.START)
                visibility = View.GONE
                setOnClickListener {
                    nodes.remove(viewMap.remove(fl))
                    root.removeView(fl)
                    hideGuides()
                }
            }

            // Key settings parameters Gear icon indicator
            val gear = ImageView(ctx).apply {
                id = 103
                setImageResource(android.R.drawable.ic_menu_preferences)
                setColorFilter(Color.parseColor("#FFB800"))
                layoutParams = FrameLayout.LayoutParams(40, 40, Gravity.BOTTOM or Gravity.END)
                visibility = View.GONE
                setOnClickListener {
                    Toast.makeText(ctx, "Configurations for ${node.label}", Toast.LENGTH_SHORT).show()
                }
            }

            fl.addView(tv)
            fl.addView(del)
            fl.addView(gear)
            styleNode(fl, false)

            var dx = 0f; var dy = 0f
            fl.setOnTouchListener { v, e ->
                when (e.action) {
                    MotionEvent.ACTION_DOWN -> {
                        selectedNode?.let { styleNode(it, false) }
                        selectedNode = fl
                        styleNode(fl, true)
                        showGuides(v.x, v.y, fl)
                        dx = v.x - e.rawX; dy = v.y - e.rawY; true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val nx = e.rawX + dx
                        val ny = e.rawY + dy
                        v.x = nx; v.y = ny
                        node.x = nx; node.y = ny
                        showGuides(nx, ny, fl)
                        InputInjector.injectTap(nx + v.width / 2f, ny + v.height / 2f)
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        hideGuides()
                        true
                    }
                    else -> false
                }
            }
            viewMap[fl] = node
            root.addView(fl)
        }

        // Top command tools structure
        val topBar = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(12, 8, 12, 8)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#EA202631"))
                setStroke(2, Color.parseColor("#3485FF"))
                cornerRadius = 24f
            }
        }

        fun makeBtn(label: String, bg: String, click: () -> Unit) = Button(ctx).apply {
            text = label; textSize = 10f; setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor(bg))
            setOnClickListener { click() }
        }

        topBar.addView(makeBtn("EXIT", "#475569") { onClose() })
        topBar.addView(makeBtn("ADD KEY", "#3485FF") {
            val n = KeyNode("K$keyCounter", 350f, 350f)
            keyCounter++
            nodes.add(n)
            addNodeView(n)
        })
        topBar.addView(makeBtn("SAVE", "#22C55E") {
            OverlayPrefs.saveNodes(ctx, gamePkg, nodes)
            Toast.makeText(ctx, "Keymap Config Saved!", Toast.LENGTH_SHORT).show()
            onClose()
        })

        root.addView(topBar, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.TOP or Gravity.CENTER_HORIZONTAL
        ).apply { topMargin = 20 })

        nodes.forEach { addNodeView(it) }
        return root
    }
}
