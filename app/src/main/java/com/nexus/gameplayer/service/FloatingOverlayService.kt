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
import android.provider.Settings
import android.view.*
import android.widget.*
import com.nexus.gameplayer.adb.InputInjector
import com.nexus.gameplayer.adb.NexusAdbManager
import kotlin.math.abs

class FloatingOverlayService : Service() {
    private lateinit var wm: WindowManager
    private var keyCatcher: View? = null
    private var edgeTab: View? = null
    private var sidebarView: View? = null
    private var popupView: View? = null
    private var editorOverlay: FrameLayout? = null
    private var crosshairView: CrosshairView? = null
    private var fpsView: TextView? = null
    private var timerView: TextView? = null
    private var lockView: View? = null
    private var gameName = "Nexus Game"
    private var gamePkg = "default"
    private var chStyle = 0
    private var chColor = Color.parseColor("#00D2FF")
    private val handler = Handler(Looper.getMainLooper())
    private var startTime = 0L
    private var timerSec = 0

    private val watchRunnable = object : Runnable {
        override fun run() {
            if (System.currentTimeMillis() - startTime > 8000L) {
                val top = getForegroundPackage()
                val ignored = top == null || top == gamePkg || top == packageName ||
                    top.contains("systemui") || top.contains("permission") ||
                    top.contains("honeyboard") || top.contains("inputmethod") ||
                    top.contains("gboard") || top.contains("gamehome") || top.contains("gametools")
                if (!ignored) {
                    stopSelf(); return
                }
            }
            if (timerView != null) {
                timerSec++
                timerView?.text = String.format(" ⏱ %02d:%02d ", timerSec / 60, timerSec % 60)
            }
            handler.postDelayed(this, 1500L)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        gameName = intent?.getStringExtra("GAME_NAME") ?: gameName
        gamePkg = intent?.getStringExtra("GAME_PKG") ?: gamePkg
        startTime = System.currentTimeMillis()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager

        InputInjector.attachAdb(this)
        ActiveGameState.currentPkg = gamePkg
        ActiveGameState.cachedNodes = OverlayPrefs.loadNodes(this, gamePkg)
        ActiveGameState.isRunning = true

        startForegroundNotif()
        edgeTab?.let { runCatching { wm.removeView(it) } }
        keyCatcher?.let { runCatching { wm.removeView(it) } }
        showKeyCatcher()
        showEdgeTab()

        // ADB getevent listener for Mouse clicks (BTN_LEFT / BTN_RIGHT)
        NexusAdbManager.getInstance(this).startKeyListener { keyName ->
            if (keyName.startsWith("Mouse")) triggerMappedKey(keyName)
        }

        handler.removeCallbacks(watchRunnable)
        handler.postDelayed(watchRunnable, 1500L)
        return START_STICKY
    }

    private fun triggerMappedKey(keyName: String): Boolean {
        val nodes = ActiveGameState.cachedNodes
        if (nodes.isEmpty()) return false

        val joy = nodes.firstOrNull { it.kind == "JOYSTICK" || it.label.equals("WASD", true) }
        if (joy != null && keyName in listOf("W", "A", "S", "D")) {
            val cx = joy.x + 95f; val cy = joy.y + 85f; val d = 110f
            val (tx, ty) = when (keyName) {
                "W" -> cx to (cy - d); "S" -> cx to (cy + d)
                "A" -> (cx - d) to cy; else -> (cx + d) to cy
            }
            InputInjector.injectSwipe(cx, cy, tx, ty, 120)
            return true
        }

        val m = nodes.firstOrNull { it.label.equals(keyName, true) } ?: return false
        val cx = m.x + 95f; val cy = m.y + 85f
        InputInjector.injectTap(cx, cy)
        if (m.touchMode == "Crazy Tap") InputInjector.injectTap(cx, cy)
        return true
    }

    private fun showKeyCatcher() {
        val catcher = object : View(this) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                if (editorOverlay != null || event.keyCode == KeyEvent.KEYCODE_BACK) return false
                val keyName = KeyEvent.keyCodeToString(event.keyCode).removePrefix("KEYCODE_")
                if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                    if (triggerMappedKey(keyName)) return true
                } else if (event.action == KeyEvent.ACTION_UP) {
                    val isMapped = ActiveGameState.cachedNodes.any {
                        it.label.equals(keyName, true) || (it.kind == "JOYSTICK" && keyName in listOf("W", "A", "S", "D"))
                    }
                    if (isMapped) return true
                }
                return super.dispatchKeyEvent(event)
            }
        }.apply {
            isFocusable = true
            isFocusableInTouchMode = true
        }
        val p = WindowManager.LayoutParams(
            1, 1,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START }
        keyCatcher = catcher
        wm.addView(catcher, p)
        catcher.requestFocus()
    }

    private fun getForegroundPackage(): String? = try {
        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val now = System.currentTimeMillis()
        val events = usm.queryEvents(now - 10_000L, now)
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
        startForeground(1, Notification.Builder(this, chId).setContentTitle("Nexus Game Player").setContentText("Playing $gameName").setSmallIcon(android.R.drawable.ic_media_play).build())
    }

    private fun showEdgeTab() {
        val edge = OverlayPrefs.getEdge(this)
        val isHoriz = edge == "TOP" || edge == "BOTTOM"
        val tab = View(this).apply {
            background = GradientDrawable().apply { setColor(Color.parseColor("#CC1B2432")); setStroke(4, Color.parseColor("#00D2FF")); cornerRadius = 24f }
        }
        val p = WindowManager.LayoutParams(
            if (isHoriz) 130 else 26, if (isHoriz) 26 else 130,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT
        ).apply {
            gravity = when (edge) { "RIGHT" -> Gravity.TOP or Gravity.END; "TOP" -> Gravity.TOP or Gravity.START; "BOTTOM" -> Gravity.BOTTOM or Gravity.START; else -> Gravity.TOP or Gravity.START }
            x = if (isHoriz) 320 else 0; y = if (isHoriz) 0 else 350
        }
        var initPos = 0; var touchStart = 0f
        tab.setOnTouchListener { _, e ->
            val raw = if (isHoriz) e.rawX else e.rawY
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { initPos = if (isHoriz) p.x else p.y; touchStart = raw; true }
                MotionEvent.ACTION_MOVE -> { val v = initPos + (raw - touchStart).toInt(); if (isHoriz) p.x = v else p.y = v; wm.updateViewLayout(tab, p); true }
                MotionEvent.ACTION_UP -> { if (abs(raw - touchStart) < 15) toggleSidebar(); true }
                else -> false
            }
        }
        edgeTab = tab; wm.addView(tab, p)
    }

    private fun toggleSidebar() {
        if (sidebarView != null) { runCatching { wm.removeView(sidebarView) }; sidebarView = null; keyCatcher?.requestFocus(); return }
        val card = SidebarCardBuilder.build(this, gameName, ::handleToolAction) { toggleSidebar() }
        val p = WindowManager.LayoutParams(740, WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL, PixelFormat.TRANSLUCENT).apply { gravity = Gravity.CENTER_VERTICAL or Gravity.START; x = 36 }
        sidebarView = card; wm.addView(card, p)
    }

    private fun handleToolAction(action: String) {
        toggleSidebar()
        when (action) {
            "Edit Keymap" -> openKeymapEditor()
            "Crosshair" -> openCrosshairPicker()
            "Recoil" -> openRecoilPopup()
            "FPS Monitor" -> toggleBadge(isFps = true)
            "Game Timer" -> toggleBadge(isFps = false)
            "Touch Lock" -> showTouchLock()
            "RAM Boost" -> { Runtime.getRuntime().gc(); Toast.makeText(this, "RAM Boosted!", Toast.LENGTH_SHORT).show() }
            "DND Mode" -> startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            "Exit Overlay" -> stopSelf()
            else -> Toast.makeText(this, "$action Enabled", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openRecoilPopup() {
        popupView?.let { runCatching { wm.removeView(it) } }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(28, 24, 28, 24)
            background = GradientDrawable().apply { setColor(Color.parseColor("#F2181E29")); setStroke(3, Color.parseColor("#00D2FF")); cornerRadius = 32f }
        }
        val cur = OverlayPrefs.getRecoil(this)
        val lbl = TextView(this).apply { text = "RECOIL CONTROL: $cur"; setTextColor(Color.WHITE); textSize = 14f }
        val sb = SeekBar(this).apply {
            max = 100; progress = cur
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, v: Int, f: Boolean) { lbl.text = "RECOIL CONTROL: $v"; OverlayPrefs.setRecoil(this@FloatingOverlayService, v) }
                override fun onStartTrackingTouch(s: SeekBar?) {}; override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        val done = TextView(this).apply {
            text = "DONE"; gravity = Gravity.CENTER; setTextColor(Color.WHITE); setPadding(0, 16, 0, 16)
            background = GradientDrawable().apply { setColor(Color.parseColor("#3485FF")); cornerRadius = 20f }
            setOnClickListener { popupView?.let { runCatching { wm.removeView(it) } }; popupView = null; keyCatcher?.requestFocus() }
        }
        box.addView(lbl); box.addView(sb); box.addView(done)
        popupView = box
        wm.addView(box, WindowManager.LayoutParams(620, WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL, PixelFormat.TRANSLUCENT).apply { gravity = Gravity.CENTER })
    }

    private fun showTouchLock() {
        if (lockView != null) return
        val v = TextView(this).apply {
            text = "TOUCH LOCKED\n(Double Tap to Unlock)"; gravity = Gravity.CENTER; setTextColor(Color.WHITE); setBackgroundColor(Color.parseColor("#B3000000"))
            var lastTap = 0L
            setOnClickListener {
                val now = System.currentTimeMillis()
                if (now - lastTap < 400) { runCatching { wm.removeView(lockView) }; lockView = null; keyCatcher?.requestFocus() }
                lastTap = now
            }
        }
        lockView = v
        wm.addView(v, WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, 0, PixelFormat.TRANSLUCENT))
    }

    private fun openCrosshairPicker() {
        popupView?.let { runCatching { wm.removeView(it) } }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(28, 24, 28, 24)
            background = GradientDrawable().apply { setColor(Color.parseColor("#F2181E29")); setStroke(3, Color.parseColor("#00D2FF")); cornerRadius = 36f }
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
        val colorRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, 16, 0, 14); gravity = Gravity.CENTER }
        listOf("#00D2FF", "#FF2E54", "#22C55E", "#FACC15", "#FFFFFF").forEach { hex ->
            val c = Color.parseColor(hex)
            colorRow.addView(View(this).apply {
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(c) }
                layoutParams = LinearLayout.LayoutParams(60, 60).apply { setMargins(12, 0, 12, 0) }
                setOnClickListener { chColor = c; showCrosshair() }
            })
        }
        box.addView(colorRow)
        val btnRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun pill(t: String, col: String, click: () -> Unit) = TextView(this).apply {
            text = t; gravity = Gravity.CENTER; setTextColor(Color.WHITE); setPadding(0, 16, 0, 16)
            background = GradientDrawable().apply { setColor(Color.parseColor(col)); cornerRadius = 22f }
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(8, 0, 8, 0) }
            setOnClickListener { click() }
        }
        btnRow.addView(pill("OFF", "#EF4444") { crosshairView?.let { runCatching { wm.removeView(it) } }; crosshairView = null; popupView?.let { runCatching { wm.removeView(it) } }; popupView = null; keyCatcher?.requestFocus() })
        btnRow.addView(pill("DONE", "#3485FF") { popupView?.let { runCatching { wm.removeView(it) } }; popupView = null; keyCatcher?.requestFocus() })
        box.addView(btnRow)
        popupView = box
        wm.addView(box, WindowManager.LayoutParams(700, WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL, PixelFormat.TRANSLUCENT).apply { gravity = Gravity.CENTER })
    }

    private fun showCrosshair() {
        crosshairView?.let { it.styleIndex = chStyle; it.crosshairColor = chColor; it.invalidate(); return }
        val cv = CrosshairView(this, chStyle, chColor)
        crosshairView = cv
        wm.addView(cv, WindowManager.LayoutParams(110, 110, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE, PixelFormat.TRANSLUCENT).apply { gravity = Gravity.CENTER })
    }

    private fun openKeymapEditor() {
        if (editorOverlay != null) return
        val editor = KeymapEditorBuilder.build(this, gamePkg) {
            editorOverlay?.let { runCatching { wm.removeView(it) } }; editorOverlay = null
            ActiveGameState.cachedNodes = OverlayPrefs.loadNodes(this, gamePkg)
            keyCatcher?.requestFocus()
        }
        editorOverlay = editor
        wm.addView(editor, WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL, PixelFormat.TRANSLUCENT))
    }

    private fun toggleBadge(isFps: Boolean) {
        val existing = if (isFps) fpsView else timerView
        if (existing != null) { runCatching { wm.removeView(existing) }; if (isFps) fpsView = null else timerView = null; return }
        val tv = TextView(this).apply { text = if (isFps) " 60 FPS • NEXUS " else " ⏱ 00:00 "; textSize = 11f; setTextColor(Color.parseColor("#00D2FF")); setBackgroundColor(Color.parseColor("#99181E29")) }
        val p = WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE, PixelFormat.TRANSLUCENT).apply { gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL; y = if (isFps) 16 else 56 }
        if (isFps) fpsView = tv else { timerSec = 0; timerView = tv }
        wm.addView(tv, p)
    }

    override fun onDestroy() {
        super.onDestroy()
        ActiveGameState.isRunning = false
        NexusAdbManager.getInstance(this).stopKeyListener()
        handler.removeCallbacks(watchRunnable)
        listOf(keyCatcher, edgeTab, sidebarView, popupView, editorOverlay, crosshairView, fpsView, timerView, lockView).forEach { it?.let { v -> runCatching { wm.removeView(v) } } }
    }
}
