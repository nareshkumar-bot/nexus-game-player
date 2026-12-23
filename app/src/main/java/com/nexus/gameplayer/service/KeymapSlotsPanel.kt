package com.nexus.gameplayer.service

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.Base64
import android.view.Gravity
import android.view.View
import android.widget.*
import org.json.JSONArray

object KeymapSlotsPanel {
    private const val SLOT_PREF = "nexus_keymap_slots"

    fun build(ctx: Context, pkg: String, onApplied: () -> Unit, onClose: () -> Unit): View {
        val prefs = ctx.getSharedPreferences(SLOT_PREF, Context.MODE_PRIVATE)
        val root = FrameLayout(ctx).apply { setBackgroundColor(Color.parseColor("#88000000")) }

        val panel = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 24, 32, 22)
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#E60D3856"), Color.parseColor("#EC071E30"), Color.parseColor("#F004121F"))
            ).apply {
                setStroke(3, Color.parseColor("#B320E3FF"))
                cornerRadius = 32f
            }
        }

        panel.addView(TextView(ctx).apply {
            text = "SAVED KEYMAPS & PRESETS"
            setTextColor(Color.parseColor("#20E3FF"))
            textSize = 15f; setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER; setPadding(0, 0, 0, 14)
        })

        val scroll = ScrollView(ctx)
        val body = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(body)

        fun section(t: String) {
            body.addView(TextView(ctx).apply {
                text = t; setTextColor(Color.parseColor("#64748B"))
                textSize = 11f; setTypeface(null, Typeface.BOLD); setPadding(0, 12, 0, 6)
            })
        }

        fun smallBtn(txt: String, bg: String, fg: Int, click: () -> Unit) = TextView(ctx).apply {
            text = txt; setTextColor(fg); textSize = 11f; setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER; setPadding(20, 12, 20, 12)
            background = GradientDrawable().apply { setColor(Color.parseColor(bg)); cornerRadius = 14f }
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { leftMargin = 8 }
            setOnClickListener { click() }
        }

        // 1. 5 Save Slots (Cloud-Sync Ready)
        section("5 KEYMAP SLOTS (CLOUD READY)")
        for (slot in 1..5) {
            val key = "${pkg}_slot_$slot"
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(16, 12, 16, 12)
                background = GradientDrawable().apply { setColor(Color.parseColor("#B30F344D")); cornerRadius = 16f }
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = 8 }
            }
            val info = TextView(ctx).apply {
                setTextColor(Color.WHITE); textSize = 12f; setTypeface(null, Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            fun refreshSlotLabel() {
                val raw = prefs.getString(key, "") ?: ""
                val cnt = runCatching { if (raw.isBlank()) 0 else JSONArray(raw).length() }.getOrDefault(0)
                info.text = if (cnt > 0) "Slot $slot  •  $cnt Keys Saved" else "Slot $slot  •  Empty"
            }
            refreshSlotLabel()
            row.addView(info)
            row.addView(smallBtn("SAVE", "#20E3FF", Color.BLACK) {
                val cur = OverlayPrefs.exportJson(ctx, pkg)
                prefs.edit().putString(key, cur).apply()
                refreshSlotLabel()
                Toast.makeText(ctx, "Saved to Slot $slot!", Toast.LENGTH_SHORT).show()
            })
            row.addView(smallBtn("LOAD", "#22C55E", Color.BLACK) {
                val raw = prefs.getString(key, "") ?: ""
                if (raw.isNotBlank() && OverlayPrefs.importJson(ctx, pkg, raw)) {
                    onApplied()
                    Toast.makeText(ctx, "Slot $slot Loaded!", Toast.LENGTH_SHORT).show()
                    onClose()
                } else {
                    Toast.makeText(ctx, "Slot $slot is empty!", Toast.LENGTH_SHORT).show()
                }
            })
            body.addView(row)
        }

        // 2. Official Pro Presets
        section("OFFICIAL PRO PRESETS")
        val presetRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        fun presetBtn(name: String, nodes: List<KeyNode>) = TextView(ctx).apply {
            text = name; setTextColor(Color.WHITE); textSize = 11f; setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER; setPadding(14, 16, 14, 16)
            background = GradientDrawable().apply { setColor(Color.parseColor("#B30F344D")); setStroke(2, Color.parseColor("#38BDF8")); cornerRadius = 16f }
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(4, 0, 4, 0) }
            setOnClickListener {
                OverlayPrefs.saveNodes(ctx, pkg, nodes)
                onApplied()
                Toast.makeText(ctx, "$name Applied!", Toast.LENGTH_SHORT).show()
                onClose()
            }
        }
        presetRow.addView(presetBtn("🔥 Free Fire Pro", listOf(
            KeyNode("WASD", 140f, 460f, "JOYSTICK", radius = 190),
            KeyNode("R-Ctrl", 920f, 320f, "VIEW", sensX = 360, sensY = 420),
            KeyNode("Mouse-L", 1220f, 500f, "TOUCH"),
            KeyNode("Mouse-R", 1240f, 300f, "TOUCH"),
            KeyNode("SPACE", 1180f, 640f, "TOUCH"),
            KeyNode("C", 1040f, 640f, "TOUCH"),
            KeyNode("R", 1100f, 220f, "TOUCH"),
            KeyNode("Q", 320f, 520f, "TOUCH"),
            KeyNode("E", 420f, 400f, "TOUCH"),
            KeyNode("1", 980f, 120f, "TOUCH"),
            KeyNode("2", 1120f, 120f, "TOUCH"),
            KeyNode("3", 1240f, 120f, "TOUCH")
        )))
        presetRow.addView(presetBtn("🎯 BGMI Pro", listOf(
            KeyNode("WASD", 140f, 460f, "JOYSTICK", radius = 190),
            KeyNode("R-Ctrl", 920f, 320f, "VIEW", sensX = 320, sensY = 320),
            KeyNode("Mouse-L", 1220f, 500f, "TOUCH"),
            KeyNode("Mouse-R", 1240f, 300f, "TOUCH"),
            KeyNode("SPACE", 1180f, 640f, "TOUCH"),
            KeyNode("C", 1060f, 640f, "TOUCH"),
            KeyNode("Z", 940f, 640f, "TOUCH"),
            KeyNode("R", 1100f, 240f, "TOUCH"),
            KeyNode("F", 860f, 420f, "TOUCH")
        )))
        body.addView(presetRow)

        // 3. Shareable Keymap Code (Export / Import via Clipboard)
        section("SHAREABLE KEYMAP CODE")
        val shareRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        val exportBtn = TextView(ctx).apply {
            text = "📋 COPY CODE"; setTextColor(Color.BLACK); textSize = 11f; setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER; setPadding(14, 16, 14, 16)
            background = GradientDrawable().apply { setColor(Color.parseColor("#20E3FF")); cornerRadius = 16f }
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = 6 }
            setOnClickListener {
                val json = OverlayPrefs.exportJson(ctx, pkg)
                val code = "NEXUS-KM:" + Base64.encodeToString(json.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("NexusKeymap", code))
                Toast.makeText(ctx, "Keymap Code Copied! Share with friends.", Toast.LENGTH_LONG).show()
            }
        }
        val importBtn = TextView(ctx).apply {
            text = "📥 IMPORT CLIPBOARD"; setTextColor(Color.WHITE); textSize = 11f; setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER; setPadding(14, 16, 14, 16)
            background = GradientDrawable().apply { setColor(Color.parseColor("#1A78FF")); cornerRadius = 16f }
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = 6 }
            setOnClickListener {
                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val clip = cm.primaryClip?.getItemAt(0)?.text?.toString()?.trim() ?: ""
                val ok = runCatching {
                    val b64 = clip.removePrefix("NEXUS-KM:").trim()
                    val decoded = String(Base64.decode(b64, Base64.DEFAULT), Charsets.UTF_8)
                    OverlayPrefs.importJson(ctx, pkg, decoded)
                }.getOrDefault(false)
                if (ok) {
                    onApplied()
                    Toast.makeText(ctx, "Keymap Imported Successfully!", Toast.LENGTH_SHORT).show()
                    onClose()
                } else {
                    Toast.makeText(ctx, "Copy a valid NEXUS-KM code first!", Toast.LENGTH_LONG).show()
                }
            }
        }
        shareRow.addView(exportBtn); shareRow.addView(importBtn)
        body.addView(shareRow)

        panel.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

        val closeBtn = TextView(ctx).apply {
            text = "CLOSE"; setTextColor(Color.WHITE); textSize = 13f; setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER; setPadding(0, 15, 0, 15)
            background = GradientDrawable().apply { setColor(Color.parseColor("#CC143D59")); cornerRadius = 18f }
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = 14 }
            setOnClickListener { onClose() }
        }
        panel.addView(closeBtn)

        root.addView(panel, FrameLayout.LayoutParams(820, FrameLayout.LayoutParams.MATCH_PARENT, Gravity.END).apply {
            setMargins(0, 20, 20, 20)
        })
        root.setOnClickListener { onClose() }
        panel.setOnClickListener { /* consume */ }
        return root
    }
}
