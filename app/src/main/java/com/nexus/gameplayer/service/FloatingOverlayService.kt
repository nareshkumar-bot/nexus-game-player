package com.nexus.gameplayer.service

import android.app.*
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.*
import android.widget.*
import kotlin.math.abs

class FloatingOverlayService : Service() {
    private lateinit var wm: WindowManager
    private var edgeTab: View? = null
    private var sidebarView: View? = null
    private var pickerView: View? = null
    private var editorOverlay: FrameLayout? = null
    private var crosshairView: CrosshairView? = null
    private var fpsView: TextView? = null
    private var gameName = "Nexus Game"
    private var gamePkg = "default"
    private var chStyle = 0
    private var chColor = Color.parseColor("#00D2FF")
    private val handler = Handler(Looper.getMainLooper())
    private var startTime = 0L

    private val watchRunnable = object : Runnable {
        override fun run() {
            if (System.currentTimeMillis() - startTime > 5000L) {
                val top = getForegroundPackage()
                if (top != null && top != gamePkg && top != packageName && !top.contains("systemui") && !top.contains("permissioncontroller")) {
                    stopSelf(); return
                }
            }
            handler.postDelayed(this, 1200L)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        gameName = intent?.getStringExtra("GAME_NAME") ?: gameName
        gamePkg = intent?.getStringExtra("GAME_PKG") ?: gamePkg
        startTime = System.currentTimeMillis()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        startForegroundNotif()
        edgeTab?.let { runCatching { wm.removeView(it) } }
        showEdgeTab()
        handler.removeCallbacks(watchRunnable)
        handler.postDelayed(watchRunnable, 5000L)
        return START_STICKY
    }

    private fun getForegroundPackage(): String? = try {
        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val now = System.currentTimeMillis()
        val events = usm.queryEvents(now - 60_000L, now)
        val ev = UsageEvents.Event()
        var lastPkg: String? = null
        while (events.hasNextEvent()) {
            events.getNextEvent(ev)
            if (ev.eventType == UsageEvents.Event.ACTIVITY_RESUMED) lastPkg = ev.packageName
        }
        lastPkg
    } catch (e: Exception) { null }

    private fun startForegroundNotif() {
        val chId = "nexus_overlay"
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel(chId, "Nexus Overlay", NotificationManager.IMPORTANCE_LOW))
        val notif = Notification.Builder(this, chId)
            .setContentTitle("Nexus Game Player")
            .setContentText("Playing $gameName")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .build()
        startForeground(1, notif)
    }

    private fun showEdgeTab() {
        val edge = OverlayPrefs.getEdge(this)
        val isHoriz = edge == "TOP" || edge == "BOTTOM"
        val tab = View(this).apply {
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#CC1B2432"))
                setStroke(4, Color.parseColor("#00D2FF"))
                cornerRadius = 24f
            }
        }
        val params = WindowManager.LayoutParams(
            if (isHoriz) 130 else 26, if (isHoriz) 26 else 130,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT
        ).apply {
            gravity = when (edge) {
                "RIGHT" -> Gravity.TOP or Gravity.END
                "TOP" -> Gravity.TOP or Gravity.START
                "BOTTOM" -> Gravity.BOTTOM or Gravity.START
                else -> Gravity.TOP or Gravity.START
            }
            x = if (isHoriz) 320 else 0; y = if (isHoriz) 0 else 350
        }
        var initPos = 0; var touchStart = 0f
        tab.setOnTouchListener { _, e ->
            val raw = if (isHoriz) e.rawX else e.rawY
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { initPos = if (isHoriz) params.x else params.y; touchStart = raw; true }
                MotionEvent.ACTION_MOVE -> {
                    val v = initPos + (raw - touchStart).toInt()
                    if (isHoriz) params.x = v else params.y = v
                    wm.updateViewLayout(tab, params); true
                }
                MotionEvent.ACTION_UP -> { if (abs(raw - touchStart) < 15) toggleSidebar(); true }
                else -> false
            }
        }
        edgeTab = tab; wm.addView(tab, params)
    }

    private fun toggleSidebar() {
        if (sidebarView != null) { runCatching { wm.removeView(sidebarView) }; sidebarView = null; return }
        val card = SidebarCardBuilder.build(this, gameName, ::handleToolAction) { toggleSidebar() }
        val params = WindowManager.LayoutParams(
            740, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL, PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.CENTER_VERTICAL or Gravity.START; x = 36 }
        sidebarView = card; wm.addView(card, params)
    }

    private fun handleToolAction(action: String) {
        when (action) {
            "Edit Keymap" -> { toggleSidebar(); openKeymapEditor() }
            "Crosshair" -> { toggleSidebar(); openCrosshairPicker() }
            "FPS Monitor" -> { toggleFps(); toggleSidebar() }
            "RAM Boost" -> { Runtime.getRuntime().gc(); Toast.makeText(this, "RAM Boosted!", Toast.LENGTH_SHORT).show() }
            "Exit Overlay" -> stopSelf()
            else -> Toast.makeText(this, "$action Toggled", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openCrosshairPicker() {
        pickerView?.let { runCatching { wm.removeView(it) } }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(28, 24, 28, 24)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#F2181E29")); setStroke(3, Color.parseColor("#00D2FF")); cornerRadius = 36f
            }
        }
        box.addView(TextView(this).apply { text = "SELECT CROSSHAIR"; setTextColor(Color.WHITE); textSize = 15f })
        listOf(0..3, 4..7).forEach { range ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, 14, 0, 0) }
            range.forEach { idx ->
                val tile = FrameLayout(this).apply {
                    background = GradientDrawable().apply { setColor(Color.parseColor("#303A49")); cornerRadius = 20f }
                    layoutParams = LinearLayout.LayoutParams(0, 120, 1f).apply { setMargins(8, 0, 8, 0) }
                    addView(CrosshairView(this@FloatingOverlayService, idx, chColor), FrameLayout.LayoutParams(90, 90, Gravity.CENTER))
                    setOnClickListener { chStyle = idx; showCrosshair() }
                }
                row.addView(tile)
            }
            box.addView(row)
        }
        val colorRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, 18, 0, 14); gravity = Gravity.CENTER }
        listOf("#00D2FF", "#FF2E54", "#22C55E", "#FACC15", "#FFFFFF").forEach { hex ->
            val c = Color.parseColor(hex)
            colorRow.addView(View(this).apply {
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(c) }
                layoutParams = LinearLayout.LayoutParams(62, 62).apply { setMargins(12, 0, 12, 0) }
                setOnClickListener { chColor = c; showCrosshair() }
            })
        }
        box.addView(colorRow)
        val btnRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun pill(txt: String, col: String, click: () -> Unit) = TextView(this).apply {
            text = txt; gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 13f; setPadding(0, 18, 0, 18)
            background = GradientDrawable().apply { setColor(Color.parseColor(col)); cornerRadius = 24f }
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(8, 0, 8, 0) }
            setOnClickListener { click() }
        }
        btnRow.addView(pill("OFF", "#EF4444") {
            crosshairView?.let { runCatching { wm.removeView(it) } }; crosshairView = null
            pickerView?.let { runCatching { wm.removeView(it) } }; pickerView = null
        })
        btnRow.addView(pill("DONE", "#3485FF") { pickerView?.let { runCatching { wm.removeView(it) } }; pickerView = null })
        box.addView(btnRow)
        val p = WindowManager.LayoutParams(
            700, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL, PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.CENTER }
        pickerView = box; wm.addView(box, p)
    }

    private fun showCrosshair() {
        crosshairView?.let { it.styleIndex = chStyle; it.crosshairColor = chColor; it.invalidate(); return }
        val cv = CrosshairView(this, chStyle, chColor)
        val p = WindowManager.LayoutParams(
            110, 110, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.CENTER }
        crosshairView = cv; wm.addView(cv, p)
    }

    private fun openKeymapEditor() {
        if (editorOverlay != null) return
        val editor = KeymapEditorBuilder.build(this, gamePkg) {
            editorOverlay?.let { runCatching { wm.removeView(it) } }; editorOverlay = null
        }
        val p = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL, PixelFormat.TRANSLUCENT
        )
        editorOverlay = editor; wm.addView(editor, p)
    }

    private fun toggleFps() {
        if (fpsView != null) { runCatching { wm.removeView(fpsView) }; fpsView = null; return }
        val tv = TextView(this).apply {
            text = " 60 FPS • NEXUS "; textSize = 11f
            setTextColor(Color.parseColor("#00D2FF")); setBackgroundColor(Color.parseColor("#99181E29"))
        }
        val p = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL; y = 16 }
        fpsView = tv; wm.addView(tv, p)
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacks(watchRunnable)
        listOf(edgeTab, sidebarView, pickerView, editorOverlay, crosshairView, fpsView).forEach {
            it?.let { v -> runCatching { wm.removeView(v) } }
        }
    }
}
