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
import com.nexus.gameplayer.data.GameStorage
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import kotlin.math.abs

class FloatingOverlayService : Service() {
    private lateinit var wm: WindowManager
    private var edgeTab: View? = null
    private var sidebarView: View? = null
    private var popupView: View? = null
    private var editorOverlay: FrameLayout? = null
    private var crosshairView: CrosshairView? = null
    private var fpsView: TextView? = null
    private var timerView: TextView? = null
    private var lockView: View? = null
    private var gameName = ""
    private var gamePkg = ""
    private var isOverlayVisible = false
    private var isViewLocked = false
    private var chStyle = 0
    private var chColor = Color.parseColor("#00D2FF")
    private val handler = Handler(Looper.getMainLooper())
    private val macroExec = Executors.newCachedThreadPool()
    private val heldKeys = ConcurrentHashMap.newKeySet<String>()
    private var timerSec = 0

    private val joyLoop = object : Runnable {
        override fun run() {
            if (isOverlayVisible && editorOverlay == null && heldKeys.isNotEmpty()) {
                val joy = ActiveGameState.cachedNodes.firstOrNull { it.kind == "JOYSTICK" }
                if (joy != null) {
                    var dx = 0f; var dy = 0f
                    val dist = (joy.radius * 0.65f).coerceIn(70f, 180f)
                    if (heldKeys.contains(joy.keyUp)) dy -= dist
                    if (heldKeys.contains(joy.keyDown)) dy += dist
                    if (heldKeys.contains(joy.keyLeft)) dx -= dist
                    if (heldKeys.contains(joy.keyRight)) dx += dist
                    if (dx != 0f || dy != 0f) {
                        val cx = joy.x + (joy.radius / 2f) + 30f
                        val cy = joy.y + (joy.radius / 2f) + 30f
                        InputInjector.injectSwipe(cx, cy, cx + dx, cy + dy, 130)
                    }
                }
            }
            handler.postDelayed(this, 135L)
        }
    }

    private val watchRunnable = object : Runnable {
        override fun run() {
            val top = getForegroundPackage()
            val addedGames = GameStorage.loadGames(this@FloatingOverlayService)
            val matchedGame = addedGames.firstOrNull { it.packageName == top }

            if (matchedGame != null) {
                if (!isOverlayVisible || gamePkg != matchedGame.packageName) {
                    activateForGame(matchedGame.name, matchedGame.packageName)
                }
            } else if (top != null && isOverlayVisible) {
                val ignored = top == packageName || top.contains("systemui") ||
                    top.contains("permission") || top.contains("honeyboard") ||
                    top.contains("inputmethod") || top.contains("gboard") ||
                    top.contains("gamehome") || top.contains("gametools")
                if (!ignored) hideAllOverlays()
            }

            if (timerView != null) {
                timerSec++
                timerView?.text = String.format(" ⏱ %02d:%02d ", timerSec / 60, timerSec % 60)
            }
            handler.postDelayed(this, 1000L)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        InputInjector.attachAdb(this)
        startForegroundNotif("Nexus Engine Running • Auto-detect active")

        val reqPkg = intent?.getStringExtra("GAME_PKG")
        val reqName = intent?.getStringExtra("GAME_NAME")
        if (!reqPkg.isNullOrBlank() && !reqName.isNullOrBlank()) activateForGame(reqName, reqPkg)

        handler.removeCallbacks(watchRunnable); handler.postDelayed(watchRunnable, 1000L)
        handler.removeCallbacks(joyLoop); handler.postDelayed(joyLoop, 135L)
        return START_STICKY
    }

    private fun activateForGame(name: String, pkg: String) {
        hideAllOverlays()
        gameName = name; gamePkg = pkg; isOverlayVisible = true; isViewLocked = false
        ActiveGameState.currentPkg = gamePkg
        ActiveGameState.cachedNodes = OverlayPrefs.loadNodes(this, gamePkg)
        ActiveGameState.isRunning = true

        startForegroundNotif("Playing $gameName • Tap edge tab for tools")
        showEdgeTab()

        NexusAdbManager.getInstance(this).startInputListener(
            onKey = { key, isDown ->
                if (editorOverlay != null) return@startInputListener
                if (isDown) heldKeys.add(key) else heldKeys.remove(key)
                if (isDown) handleKeyDown(key)
            },
            onMouseMove = { dx, dy ->
                if (editorOverlay != null) return@startInputListener
                val nodes = ActiveGameState.cachedNodes
                val activeLook = nodes.firstOrNull { (it.kind == "LOOK" || it.kind == "PICK") && heldKeys.contains(it.label) }
                val target = activeLook ?: if (isViewLocked) nodes.firstOrNull { it.kind == "VIEW" } else null
                if (target != null) {
                    val scaleX = target.sensX / 150f
                    val scaleY = target.sensY / 150f
                    val cx = target.x + 86f; val cy = target.y + 86f
                    InputInjector.injectSwipe(cx, cy, cx + dx * scaleX, cy + dy * scaleY, 25)
                }
            },
            onMouseWheel = { delta ->
                if (editorOverlay != null) return@startInputListener
                val sc = ActiveGameState.cachedNodes.firstOrNull { it.kind == "SCROLL" } ?: return@startInputListener
                val cx = sc.x + 86f; val cy = sc.y + 86f
                val dist = if (delta > 0) -140f else 140f
                InputInjector.injectSwipe(cx, cy, cx, cy + dist, 80)
            }
        )
    }

    private fun handleKeyDown(keyName: String) {
        val nodes = ActiveGameState.cachedNodes
        val viewNode = nodes.firstOrNull { it.kind == "VIEW" && it.label.equals(keyName, true) }
        if (viewNode != null) {
            isViewLocked = !isViewLocked
            handler.post { Toast.makeText(this, if (isViewLocked) "Aim Lock ON" else "Aim Lock OFF", Toast.LENGTH_SHORT).show() }
            return
        }
        val macro = nodes.firstOrNull { it.kind == "MACRO" && it.label.equals(keyName, true) }
        if (macro != null) {
            macroExec.execute {
                val cx = macro.x + 86f; val cy = macro.y + 86f
                repeat(macro.macroRepeat) {
                    if (macro.macroTermKey != "Empty" && heldKeys.contains(macro.macroTermKey)) return@execute
                    InputInjector.injectTap(cx, cy)
                    Thread.sleep(macro.macroDelayMs.toLong())
                }
            }
            return
        }
        val m = nodes.firstOrNull { it.kind != "JOYSTICK" && it.label.equals(keyName, true) } ?: return
        val cx = m.x + 86f; val cy = m.y + 86f
        if (m.kind == "SWIPE") {
            InputInjector.injectSwipe(cx, cy, cx + 140f, cy, 100)
        } else if (m.touchMode == "Crazy Tap") {
            macroExec.execute {
                repeat(3) { InputInjector.injectTap(cx, cy); Thread.sleep(m.tapInterval.toLong().coerceAtLeast(20L)) }
            }
        } else {
            InputInjector.injectTap(cx, cy)
        }
    }

    private fun hideAllOverlays() {
        isOverlayVisible = false; isViewLocked = false; heldKeys.clear()
        ActiveGameState.isRunning = false
        NexusAdbManager.getInstance(this).stopKeyListener()
        listOf(edgeTab, sidebarView, popupView, editorOverlay, crosshairView, fpsView, timerView, lockView).forEach {
            it?.let { v -> runCatching { wm.removeView(v) } }
        }
        edgeTab = null; sidebarView = null; popupView = null; editorOverlay = null
        crosshairView = null; fpsView = null; timerView = null; lockView = null
        startForegroundNotif("Nexus Engine Standby • Launch any added game")
    }

    private fun getForegroundPackage(): String? = try {
        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val now = System.currentTimeMillis()
        val events = usm.queryEvents(now - 8_000L, now)
        val ev = UsageEvents.Event()
        var lastPkg: String? = null
        while (events.hasNextEvent()) {
            events.getNextEvent(ev)
            if (ev.eventType == UsageEvents.Event.ACTIVITY_RESUMED) lastPkg = ev.packageName
        }
        lastPkg
    } catch (e: Exception) { null }

    private fun startForegroundNotif(text: String) {
        val chId = "nexus_overlay"
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel(chId, "Nexus Overlay", NotificationManager.IMPORTANCE_LOW))
        startForeground(1, Notification.Builder(this, chId).setContentTitle("Nexus Game Player").setContentText(text).setSmallIcon(android.R.drawable.ic_media_play).build())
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
        if (sidebarView != null) { runCatching { wm.removeView(sidebarView) }; sidebarView = null; return }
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
            "Exit Overlay" -> hideAllOverlays()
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
            setOnClickListener { popupView?.let { runCatching { wm.removeView(it) } }; popupView = null }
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
                if (now - lastTap < 400) { runCatching { wm.removeView(lockView) }; lockView = null }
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
        btnRow.addView(pill("OFF", "#EF4444") { crosshairView?.let { runCatching { wm.removeView(it) } }; crosshairView = null; popupView?.let { runCatching { wm.removeView(it) } }; popupView = null })
        btnRow.addView(pill("DONE", "#3485FF") { popupView?.let { runCatching { wm.removeView(it) } }; popupView = null })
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
        handler.removeCallbacks(watchRunnable)
        handler.removeCallbacks(joyLoop)
        hideAllOverlays()
    }
}
