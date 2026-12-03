package com.nexus.gameplayer.service

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.*
import android.widget.*

object KeymapEditorBuilder {
    fun build(ctx: Context, gamePkg: String, onClose: () -> Unit): FrameLayout {
        val root = FrameLayout(ctx).apply { setBackgroundColor(Color.parseColor("#66000000")) }
        val nodes = OverlayPrefs.loadNodes(ctx, gamePkg)
        val viewMap = mutableMapOf<TextView, KeyNode>()
        var selectedView: TextView? = null
        var keyCounter = nodes.size + 1

        fun styleNode(tv: TextView, selected: Boolean) {
            tv.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#B31A2230"))
                setStroke(4, Color.parseColor(if (selected) "#FFB800" else "#00D2FF"))
            }
        }

        fun addNodeView(node: KeyNode) {
            val size = if (node.label == "WASD") 170 else 110
            val tv = TextView(ctx).apply {
                text = node.label
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
                textSize = 12f
                layoutParams = FrameLayout.LayoutParams(size, size)
                x = node.x
                y = node.y
            }
            styleNode(tv, false)
            var dx = 0f; var dy = 0f
            tv.setOnTouchListener { v, e ->
                when (e.action) {
                    MotionEvent.ACTION_DOWN -> {
                        selectedView?.let { styleNode(it, false) }
                        selectedView = tv
                        styleNode(tv, true)
                        dx = v.x - e.rawX; dy = v.y - e.rawY; true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        v.x = e.rawX + dx; v.y = e.rawY + dy
                        node.x = v.x; node.y = v.y; true
                    }
                    else -> false
                }
            }
            viewMap[tv] = node
            root.addView(tv)
        }

        val topBar = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(16, 12, 16, 12)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#E6202631"))
                setStroke(2, Color.parseColor("#3485FF"))
                cornerRadius = 32f
            }
        }

        fun makeBtn(label: String, color: String, click: () -> Unit) = Button(ctx).apply {
            text = label
            textSize = 11f
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor(color))
            setOnClickListener { click() }
        }

        topBar.addView(makeBtn("EXIT", "#475569") { onClose() })
        topBar.addView(makeBtn("+ ADD", "#3485FF") {
            val n = KeyNode("K$keyCounter", 420f, 320f)
            keyCounter++
            nodes.add(n)
            addNodeView(n)
        })
        topBar.addView(makeBtn("DEL", "#EF4444") {
            selectedView?.let { tv ->
                nodes.remove(viewMap.remove(tv))
                root.removeView(tv)
                selectedView = null
            } ?: Toast.makeText(ctx, "Pehle koi key tap karo", Toast.LENGTH_SHORT).show()
        })
        topBar.addView(makeBtn("SAVE", "#22C55E") {
            OverlayPrefs.saveNodes(ctx, gamePkg, nodes)
            Toast.makeText(ctx, "Keymap Saved!", Toast.LENGTH_SHORT).show()
            onClose()
        })

        root.addView(topBar, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.TOP or Gravity.CENTER_HORIZONTAL
        ).apply { topMargin = 24 })

        nodes.forEach { addNodeView(it) }
        return root
    }
}
