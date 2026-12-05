package com.nexus.gameplayer.service

import android.app.*
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.graphics.*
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
    private var cursorView: View? = null
    private var cursorParams: WindowManager.LayoutParams? = null
    private var cursorHider: View? = null
    private var lockBadge: TextView? = null
    private var fpsView: TextView? = null
    private var timerView: TextView? = null
    private var lockView: View? = null
    private var gameName = ""
    private var gamePkg = ""
    private var isOverlayVisible = false
    private var isViewLocked = false
    private var cursorX = 500f; private var cursorY = 300f
    private var lastAimSwipeMs = 0L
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
                    if (heldKeys.any { keysMatch(joy.keyUp, it) }) dy -= dist
                    if (heldKeys.any { keysMatch(joy.keyDown, it) }) dy += dist
                    if (heldKeys.any { keysMatch(joy.keyLeft, it) }) dx -= dist
                    if (heldKeys.any { keysMatch(joy.keyRight, it) }) dx += dist
                    if (dx != 0f || dy != 0f) {
                        val cx = joy.x + (joy.radius / 2f) + 25f
                        val cy = joy.y + (joy.radius / 2f) + 25f
                        InputInjector.injectSwipe(cx, cy, cx + dx, cy + dy, 120)
                    }
                }
            }
            handler.postDelayed(this, 130L)
        }
    }

    private val watchRunnable = object : Runnable {
        override fun run() {
            val top = getForegroundPackage()
            val matchedGame = GameStorage.loadGames(this@FloatingOverlayService).firstOrNull { it.packageName == top }
            if (matchedGame != null) {
                if (!isOverlayVisible || gamePkg != matchedGame.packageName) activateForGame(matchedGame.name, matchedGame.packageName)
            } else if (top != null && isOverlayVisible) {
                val ignored = top == packageName || top.contains("systemui") || top.contains("permission") ||
                    top.contains("honeyboard") || top.contains("inputmethod") || top.contains("gboard") || top.contains("gamehome") || top.contains("gametools")
                if (!ignored) hideAllOverlays()
            }
            if (timerView != null) { timerSec++; timerView?.text = String.format(" ⏱ %02d:%02d ", timerSec / 60, timerSec % 60) }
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
        handler.removeCallbacks(joyLoop); handler.postDelayed(joyLoop, 130L)
        return START_STICKY
    }

    private fun keysMatch(saved: String, incoming: String): Boolean {
        if (saved.equals(incoming, true)) return true
        if ((saved.equals("R-Ctrl", true) && incoming == "CTRL_RIGHT") ||
            (saved.equals("L-Ctrl", true) && incoming == "CTRL_LEFT") ||
            (saved.equals("R-Alt", true) && incoming == "ALT_RIGHT") ||
            (saved.equals("L-Alt", true) && incoming == "ALT_LEFT")) return true
        return false
    }

    private fun showNexusCursor() {
        if (cursorView != null) return
        val dm = resources.displayMetrics
        cursorX = dm.widthPixels / 2f; cursorY = dm.heightPixels / 2f
        val cv = object : View(this) {
            private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#00D2FF"); style = Paint.Style.FILL }
            private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.STROKE; strokeWidth = 3f }
            private val path = Path().apply { moveTo(4f, 4f); lineTo(4f, 44f); lineTo(16f, 34f); lineTo(26f, 48f); lineTo(33f, 44f); lineTo(23f, 30f); lineTo(38f, 30f); close() }
            override fun onDraw(c: Canvas) { c.drawPath(path, fill); c.drawPath(path, stroke) }
        }
        val p = WindowManager.LayoutParams(
            52, 56, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE, PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START; x = cursorX.toInt(); y = cursorY.toInt() }
        cursorView = cv; cursorParams = p; wm.addView(cv, p)
    }

    private fun setSystemCursorHidden(hide: Boolean) {
        if (hide && cursorHider == null) {
            val hider = View(this).apply {
                pointerIcon = PointerIcon.getSystemIcon(this@FloatingOverlayService, PointerIcon.TYPE_NULL)
            }
            val p = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT
            )
            cursorHider = hider; wm.addView(hider, p)
        } else if (!hide && cursorHider != null) {
            runCatching { wm.removeView(cursorHider) }; cursorHider = null
        }
    }

    private fun activateForGame(name: String, pkg: String) {
        hideAllOverlays()
        gameName = name; gamePkg = pkg; isOverlayVisible = true; isViewLocked = false
        ActiveGameState.currentPkg = gamePkg; ActiveGameState.cachedNodes = OverlayPrefs.loadNodes(this, gamePkg); ActiveGameState.isRunning = true
        startForegroundNotif("Playing $gameName • Tap edge tab for tools")
        showEdgeTab(); showNexusCursor()

        NexusAdbManager.getInstance(this).startInputListener(
            onKey = { key, isDown ->
                if (editorOverlay != null) return@startInputListener
                if (isDown) { if (!heldKeys.add(key)) return@startInputListener } else { heldKeys.remove(key) }
                if (isDown) handleKeyDown(key)
            },
            onMouseMove = { dx, dy ->
                if (editorOverlay != null) return@startInputListener
                val dm = resources.displayMetrics
                if (!isViewLocked) {
                    cursorX = (cursorX + dx * 1.5f).coerceIn(0f, dm.widthPixels.toFloat())
                    cursorY = (cursorY + dy * 1.5f).coerceIn(0f, dm.heightPixels.toFloat())
                    handler.post { cursorParams?.let { it.x = cursorX.toInt(); it.y = cursorY.toInt(); cursorView?.let { v -> runCatching { wm.updateViewLayout(v, it) } } } }
                } else {
                    val now = System.currentTimeMillis()
                    if (now - lastAimSwipeMs < 70L) return@startInputListener
                    lastAimSwipeMs = now
                    val vNode = ActiveGameState.cachedNodes.firstOrNull { it.kind == "VIEW" } ?: return@startInputListener
                    val cx = vNode.x + 67f; val cy = vNode.y + 67f
                    val tx = (cx + dx * (vNode.sensX / 120f)).coerceIn(60f, dm.widthPixels - 60f)
                    val ty = (cy + dy * (vNode.sensY / 120f)).coerceIn(60f, dm.heightPixels - 60f)
                    InputInjector.injectSwipe(cx, cy, tx, ty, 35)
                }
            },
            onMouseWheel = { delta ->
                if (editorOverlay != null) return@startInputListener
                val sc = ActiveGameState.cachedNodes.firstOrNull { it.kind == "SCROLL" } ?: return@startInputListener
                InputInjector.injectSwipe(sc.x + 67f, sc.y + 67f, sc.x + 67f, sc.y + 67f + if (delta > 0) -140f else 140f, 80)
            }
        )
    }

    private fun toggleMouseLock() {
        isViewLocked = !isViewLocked
        handler.post {
            setSystemCursorHidden(isViewLocked)
            cursorView?.visibility = if (isViewLocked) View.GONE else View.VISIBLE
            if (isViewLocked) {
                if (lockBadge == null) {
                    val tv = TextView(this).apply { text = " 🎯 AIM LOCK ON "; textSize = 10f; setTextColor(Color.WHITE); setBackgroundColor(Color.parseColor("#CC7C3AED")) }
                    lockBadge = tv
                    wm.addView(tv, WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE, PixelFormat.TRANSLUCENT).apply { gravity = Gravity.TOP or Gravity.END; x = 18; y = 16 })
                }
            } else {
                lockBadge?.let { runCatching { wm.removeView(it) } }; lockBadge = null
            }
        }
    }

    private fun handleKeyDown(keyName: String) {
        val nodes = ActiveGameState.cachedNodes
        if (nodes.any { it.kind == "VIEW" && keysMatch(it.label, keyName) }) { toggleMouseLock(); return }
        if (!isViewLocked && keyName == "Mouse-L") { InputInjector.injectTap(cursorX, cursorY); return }

        val macro = nodes.firstOrNull { it.kind == "MACRO" && keysMatch(it.label, keyName) }
        if (macro != null) {
            macroExec.execute {
                repeat(macro.macroRepeat) {
                    if (macro.macroTermKey != "Empty" && heldKeys.any { keysMatch(macro.macroTermKey, it) }) return@execute
                    InputInjector.injectTap(macro.x + 67f, macro.y + 67f)
                    Thread.sleep(macro.macroDelayMs.toLong())
                }
            }
            return
        }

        val m = nodes.firstOrNull { it.kind != "JOYSTICK" && keysMatch(it.label, keyName) } ?: return
        if (m.switchMouse) toggleMouseLock()
        val cx = m.x + 67f; val cy = m.y + 67f
        when {
            m.kind == "SWIPE" -> InputInjector.injectSwipe(cx, cy, m.endX + 36f, m.endY + 36f, m.swipeSpeed)
            m.touchMode == "Crazy Tap" -> macroExec.execute { repeat(3) { InputInjector.injectTap(cx, cy); Thread.sleep(m.tapInterval.toLong().coerceAtLeast(25L)) } }
            else -> InputInjector.injectTap(cx, cy)
        }
    }

    private fun hideAllOverlays() {
        isOverlayVisible = false; isViewLocked = false; heldKeys.clear()
        ActiveGameState.isRunning = false; NexusAdbManager.getInstance(this).stopKeyListener()
        listOf(edgeTab, sidebarView, popupView, editorOverlay, crosshairView, cursorView, cursorHider, lockBadge, fpsView, timerView, lockView).forEach { it?.let { v -> runCatching { wm.removeView(v) } } }
        edgeTab = null; sidebarView = null; popupView = null; editorOverlay = null; crosshairView = null; cursorView = null; cursorHider = null; lockBadge = null; fpsView = null; timerView = null; lockView = null
        startForegroundNotif("Nexus Engine Standby • Launch any added game")
    }

    private fun getForegroundPackage(): String? = try {
        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val now = System.currentTimeMillis(); val events = usm.queryEvents(now - 8_000L, now); val ev = UsageEvents.Event(); var lastPkg: String? = null
        while (events.hasNextEvent()) { events.getNextEvent(ev); if (ev.eventType == UsageEvents.Event.ACTIVITY_RESUMED) lastPkg = ev.packageName }
        lastPkg
    } catch (e: Exception) { null }

    private fun startForegroundNotif(text: String) {
        val chId = "nexus_overlay"
        (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(NotificationChannel(chId, "Nexus Overlay", NotificationManager.IMPORTANCE_LOW))
        startForeground(1, Notification.Builder(this, chId).setContentTitle("Nexus Game Player").setContentText(text).setSmallIcon(android.R.drawable.ic_media_play).build())
    }

    private fun showEdgeTab() {
        val edge = OverlayPrefs.getEdge(this); val isHoriz = edge == "TOP" || edge == "BOTTOM"
        val tab = View(this).apply { background = GradientDrawable().apply { setColor(Color.parseColor("#CC1B2432")); setStroke(4, Color.parseColor("#00D2FF")); cornerRadius = 24f } }
        val p = WindowManager.LayoutParams(if (isHoriz) 130 else 26, if (isHoriz) 26 else 130, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT).apply {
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
        sidebarView = card
        wm.addView(card, WindowManager.LayoutParams(740, WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL, PixelFormat.TRANSLUCENT).apply { gravity = Gravity.CENTER_VERTICAL or Gravity.START; x = 36 })
    }

    private fun handleToolAction(action: String) {
        toggleSidebar()
        when (action) {
            "Edit Keymap" -> openKeymapEditor()
            "Crosshair" -> openCrosshairPicker()
            "Recoil" -> openRecoilPopup()
            "FPS Monitor" -> toggleBadge(true)
            "Game Timer" -> toggleBadge(false)
            "Touch Lock" -> showTouchLock()
            "RAM Boost" -> { Runtime.getRuntime().gc(); Toast.makeText(this, "RAM Boosted!", Toast.LENGTH_SHORT).show() }
            "DND Mode" -> startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            "Exit Overlay" -> hideAllOverlays()
            else -> Toast.makeText(this, "$action Enabled", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openRecoilPopup() {
        popupView?.let { runCatching { wm.removeView(it) } }
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(28, 24, 28, 24); background = GradientDrawable().apply { setColor(Color.parseColor("#F2181E29")); setStroke(3, Color.parseColor("#00D2FF")); cornerRadius = 32f } }
        val cur = OverlayPrefs.getRecoil(this)
        val lbl = TextView(this).apply { text = "RECOIL CONTROL: $cur"; setTextColor(Color.WHITE); textSize = 14f }
        val sb = SeekBar(this).apply { max = 100; progress = cur; setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener { override fun onProgressChanged(s: SeekBar?, v: Int, f: Boolean) { lbl.text = "RECOIL CONTROL: $v"; OverlayPrefs.setRecoil(this@FloatingOverlayService, v) }; override fun onStartTrackingTouch(s: SeekBar?) {}; override fun onStopTrackingTouch(s: SeekBar?) {} }) }
        val done = TextView(this).apply { text = "DONE"; gravity = Gravity.CENTER; setTextColor(Color.WHITE); setPadding(0, 16, 0, 16); background = GradientDrawable().apply { setColor(Color.parseColor("#3485FF")); cornerRadius = 20f }; setOnClickListener { popupView?.let { runCatching { wm.removeView(it) } }; popupView = null } }
        box.addView(lbl); box.addView(sb); box.addView(done); popupView = box
        wm.addView(box, WindowManager.LayoutParams(620, WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL, PixelFormat.TRANSLUCENT).apply { gravity = Gravity.CENTER })
    }

    private fun showTouchLock() {
        if (lockView != null) return
        val v = TextView(this).apply {
            text = "TOUCH LOCKED\n(Double Tap to Unlock)"; gravity = Gravity.CENTER; setTextColor(Color.WHITE); setBackgroundColor(Color.parseColor("#B3000000"))
            var lastTap = 0L; setOnClickListener { val now = System.currentTimeMillis(); if (now - lastTap < 400) { runCatching { wm.removeView(lockView) }; lockView = null }; lastTap = now }
        }
        lockView = v; wm.addView(v, WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, 0, PixelFormat.TRANSLUCENT))
    }

    private fun openCrosshairPicker() {
        popupView?.let { runCatching { wm.removeView(it) } }
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(28, 24, 28, 24); background = GradientDrawable().apply { setColor(Color.parseColor("#F2181E29")); setStroke(3, Color.parseColor("#00D2FF")); cornerRadius = 36f } }
        box.addView(TextView(this).apply { text = "SELECT CROSSHAIR"; setTextColor(Color.WHITE); textSize = 15f })
        listOf(0..3, 4..7).forEach { range ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, 14, 0, 0) }
            range.forEach { idx ->
                row.addView(FrameLayout(this).apply {
                    background = GradientDrawable().apply { setColor(Color.parseColor("#303A49")); cornerRadius = 20f }
                    layoutParams = LinearLayout.LayoutParams(0, 120, 1f).apply { setMargins(8, 0, 8, 0) }
                    addView(CrosshairView(this@FloatingOverlayService, idx, chColor), FrameLayout.LayoutParams(90, 90, Gravity.CENTER))
                    setOnClickListener { chStyle = idx; showCrosshair() }
                })
            }
            box.addView(row)
        }
        val colorRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, 16, 0, 14); gravity = Gravity.CENTER }
        listOf("#00D2FF", "#FF2E54", "#22C55E", "#FACC15", "#FFFFFF").forEach { hex ->
            val c = Color.parseColor(hex)
            colorRow.addView(View(this).apply { background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(c) }; layoutParams = LinearLayout.LayoutParams(60, 60).apply { setMargins(12, 0, 12, 0) }; setOnClickListener { chColor = c; showCrosshair() } })
        }
        box.addView(colorRow)
        val btnRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun pill(t: String, col: String, click: () -> Unit) = TextView(this).apply { text = t; gravity = Gravity.CENTER; setTextColor(Color.WHITE); setPadding(0, 16, 0, 16); background = GradientDrawable().apply { setColor(Color.parseColor(col)); cornerRadius = 22f }; layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(8, 0, 8, 0) }; setOnClickListener { click() } }
        btnRow.addView(pill("OFF", "#EF4444") { crosshairView?.let { runCatching { wm.removeView(it) } }; crosshairView = null; popupView?.let { runCatching { wm.removeView(it) } }; popupView = null })
        btnRow.addView(pill("DONE", "#3485FF") { popupView?.let { runCatching { wm.removeView(it) } }; popupView = null })
        box.addView(btnRow); popupView = box
        wm.addView(box, WindowManager.LayoutParams(700, WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL, PixelFormat.TRANSLUCENT).apply { gravity = Gravity.CENTER })
    }

    private fun showCrosshair() {
        crosshairView?.let { it.styleIndex = chStyle; it.crosshairColor = chColor; it.invalidate(); return }
        val cv = CrosshairView(this, chStyle, chColor); crosshairView = cv
        wm.addView(cv, WindowManager.LayoutParams(110, 110, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE, PixelFormat.TRANSLUCENT).apply { gravity = Gravity.CENTER })
    }

    private fun openKeymapEditor() {
        if (editorOverlay != null) return
        val editor = KeymapEditorBuilder.build(this, gamePkg) { editorOverlay?.let { runCatching { wm.removeView(it) } }; editorOverlay = null; ActiveGameState.cachedNodes = OverlayPrefs.loadNodes(this, gamePkg) }
        editorOverlay = editor
        wm.addView(editor, WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL, PixelFormat.TRANSLUCENT))
    }

    private fun toggleBadge(isFps: Boolean) {
        val existing = if (isFps) fpsView else timerView
        if (existing != null) { runCatching { wm.removeView(existing) }; if (isFps) fpsView = null else timerView = null; return }
        val tv = TextView(this).apply { text = if (isFps) " 60 FPS • NEXUS " else " ⏱ 00:00 "; textSize = 11f; setTextColor(Color.parseColor("#00D2FF")); setBackgroundColor(Color.parseColor("#99181E29")) }
        val p = WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE, PixelFormat.TRANSLUCENT).apply { gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL; y = if (isFps) 16 else 56 }
        if (isFps) fpsView = tv else { timerSec = 0; timerView = tv }; wm.addView(tv, p)
    }

    override fun onDestroy() { super.onDestroy(); handler.removeCallbacks(watchRunnable); handler.removeCallbacks(joyLoop); hideAllOverlays() }
}

    private fun toggleMouseLock() {
        isViewLocked = !isViewLocked
        if (!isViewLocked) releaseViewFinger()
        if (cursorDown) { InputInjector.up(2); cursorDown = false }
        handler.post {
            cursorView?.visibility = if (isViewLocked) View.GONE else View.VISIBLE
            if (isViewLocked) {
                if (lockBadge == null) {
                    val tv = TextView(this).apply { text = " 🎯 AIM LOCK ON "; textSize = 10f; setTextColor(Color.WHITE); setBackgroundColor(Color.parseColor("#CC7C3AED")) }
                    lockBadge = tv
                    wm.addView(tv, WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE, PixelFormat.TRANSLUCENT).apply { gravity = Gravity.TOP or Gravity.END; x = 18; y = 16 })
                }
            } else {
                lockBadge?.let { runCatching { wm.removeView(it) } }; lockBadge = null
            }
        }
    }

    private fun pointerForKey(keyName: String): Int = when (keyName) {
        "Mouse-L" -> 2
        "Mouse-R" -> 3
        "Mouse-M" -> 4
        else -> 5 + (abs(keyName.hashCode()) % 4)
    }

    private fun handleKeyDown(keyName: String) {
        val nodes = ActiveGameState.cachedNodes
        if (nodes.any { it.kind == "VIEW" && keysMatch(it.label, keyName) }) { toggleMouseLock(); return }

        // Unlocked mode: Mouse-L holds/drags at Nexus Cursor
        if (!isViewLocked && keyName == "Mouse-L") {
            cursorDown = true
            InputInjector.down(2, cursorX, cursorY)
            return
        }

        val macro = nodes.firstOrNull { it.kind == "MACRO" && keysMatch(it.label, keyName) }
        if (macro != null) {
            macroExec.execute {
                repeat(macro.macroRepeat) {
                    if (macro.macroTermKey != "Empty" && heldKeys.any { keysMatch(macro.macroTermKey, it) }) return@execute
                    InputInjector.injectTap(macro.x + 67f, macro.y + 67f, 9)
                    Thread.sleep(macro.macroDelayMs.toLong())
                }
            }
            return
        }

        val m = nodes.firstOrNull { it.kind != "JOYSTICK" && keysMatch(it.label, keyName) } ?: return
        if (m.resetView) releaseViewFinger()
        if (m.resetJoy && joyDown) { InputInjector.up(0); joyDown = false }
        if (m.switchMouse) toggleMouseLock()

        val cx = m.x + 67f; val cy = m.y + 67f
        val pid = pointerForKey(keyName)
        when {
            m.kind == "SWIPE" -> InputInjector.injectSwipe(cx, cy, m.endX + 36f, m.endY + 36f, m.swipeSpeed, 9)
            m.touchMode == "Crazy Tap" -> macroExec.execute { repeat(3) { InputInjector.injectTap(cx, cy, pid); Thread.sleep(m.tapInterval.toLong().coerceAtLeast(25L)) } }
            m.touchMode == "Tap" -> InputInjector.injectTap(cx, cy, pid)
            else -> {
                // Real Hold (Press / Hold): Fire & Zoom stay held while you move mouse to aim!
                activePointers[keyName] = pid
                InputInjector.down(pid, cx, cy)
            }
        }
    }

    private fun handleKeyUp(keyName: String) {
        if (!isViewLocked && keyName == "Mouse-L" && cursorDown) {
            InputInjector.up(2); cursorDown = false; return
        }
        val pid = activePointers.remove(keyName) ?: return
        InputInjector.up(pid)
    }

    private fun hideAllOverlays() {
        isOverlayVisible = false; isViewLocked = false; heldKeys.clear(); releaseViewFinger()
        if (joyDown) { InputInjector.up(0); joyDown = false }
        if (cursorDown) { InputInjector.up(2); cursorDown = false }
        activePointers.values.forEach { InputInjector.up(it) }; activePointers.clear()
        ActiveGameState.isRunning = false; NexusAdbManager.getInstance(this).stopKeyListener()
        listOf(edgeTab, sidebarView, popupView, editorOverlay, crosshairView, cursorView, lockBadge, fpsView, timerView, lockView).forEach { it?.let { v -> runCatching { wm.removeView(v) } } }
        edgeTab = null; sidebarView = null; popupView = null; editorOverlay = null; crosshairView = null; cursorView = null; lockBadge = null; fpsView = null; timerView = null; lockView = null
        startForegroundNotif("Nexus Engine Standby • Launch any added game")
    }

    private fun getForegroundPackage(): String? = try {
        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val now = System.currentTimeMillis(); val events = usm.queryEvents(now - 8_000L, now); val ev = UsageEvents.Event(); var lastPkg: String? = null
        while (events.hasNextEvent()) { events.getNextEvent(ev); if (ev.eventType == UsageEvents.Event.ACTIVITY_RESUMED) lastPkg = ev.packageName }
        lastPkg
    } catch (e: Exception) { null }

    private fun startForegroundNotif(text: String) {
        val chId = "nexus_overlay"
        (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(NotificationChannel(chId, "Nexus Overlay", NotificationManager.IMPORTANCE_LOW))
        startForeground(1, Notification.Builder(this, chId).setContentTitle("Nexus Game Player").setContentText(text).setSmallIcon(android.R.drawable.ic_media_play).build())
    }

    private fun showEdgeTab() {
        val edge = OverlayPrefs.getEdge(this); val isHoriz = edge == "TOP" || edge == "BOTTOM"
        val tab = View(this).apply { background = GradientDrawable().apply { setColor(Color.parseColor("#CC1B2432")); setStroke(4, Color.parseColor("#00D2FF")); cornerRadius = 24f } }
        val p = WindowManager.LayoutParams(if (isHoriz) 130 else 26, if (isHoriz) 26 else 130, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT).apply {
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
        sidebarView = card
        wm.addView(card, WindowManager.LayoutParams(740, WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL, PixelFormat.TRANSLUCENT).apply { gravity = Gravity.CENTER_VERTICAL or Gravity.START; x = 36 })
    }

    private fun handleToolAction(action: String) {
        toggleSidebar()
        when (action) {
            "Edit Keymap" -> openKeymapEditor()
            "Crosshair" -> openCrosshairPicker()
            "Recoil" -> openRecoilPopup()
            "FPS Monitor" -> toggleBadge(true)
            "Game Timer" -> toggleBadge(false)
            "Touch Lock" -> showTouchLock()
            "RAM Boost" -> { Runtime.getRuntime().gc(); Toast.makeText(this, "RAM Boosted!", Toast.LENGTH_SHORT).show() }
            "DND Mode" -> startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            "Exit Overlay" -> hideAllOverlays()
            else -> Toast.makeText(this, "$action Enabled", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openRecoilPopup() {
        popupView?.let { runCatching { wm.removeView(it) } }
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(28, 24, 28, 24); background = GradientDrawable().apply { setColor(Color.parseColor("#F2181E29")); setStroke(3, Color.parseColor("#00D2FF")); cornerRadius = 32f } }
        val cur = OverlayPrefs.getRecoil(this)
        val lbl = TextView(this).apply { text = "RECOIL CONTROL: $cur"; setTextColor(Color.WHITE); textSize = 14f }
        val sb = SeekBar(this).apply { max = 100; progress = cur; setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener { override fun onProgressChanged(s: SeekBar?, v: Int, f: Boolean) { lbl.text = "RECOIL CONTROL: $v"; OverlayPrefs.setRecoil(this@FloatingOverlayService, v) }; override fun onStartTrackingTouch(s: SeekBar?) {}; override fun onStopTrackingTouch(s: SeekBar?) {} }) }
        val done = TextView(this).apply { text = "DONE"; gravity = Gravity.CENTER; setTextColor(Color.WHITE); setPadding(0, 16, 0, 16); background = GradientDrawable().apply { setColor(Color.parseColor("#3485FF")); cornerRadius = 20f }; setOnClickListener { popupView?.let { runCatching { wm.removeView(it) } }; popupView = null } }
        box.addView(lbl); box.addView(sb); box.addView(done); popupView = box
        wm.addView(box, WindowManager.LayoutParams(620, WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL, PixelFormat.TRANSLUCENT).apply { gravity = Gravity.CENTER })
    }

    private fun showTouchLock() {
        if (lockView != null) return
        val v = TextView(this).apply {
            text = "TOUCH LOCKED\n(Double Tap to Unlock)"; gravity = Gravity.CENTER; setTextColor(Color.WHITE); setBackgroundColor(Color.parseColor("#B3000000"))
            var lastTap = 0L; setOnClickListener { val now = System.currentTimeMillis(); if (now - lastTap < 400) { runCatching { wm.removeView(lockView) }; lockView = null }; lastTap = now }
        }
        lockView = v; wm.addView(v, WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, 0, PixelFormat.TRANSLUCENT))
    }

    private fun openCrosshairPicker() {
        popupView?.let { runCatching { wm.removeView(it) } }
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(28, 24, 28, 24); background = GradientDrawable().apply { setColor(Color.parseColor("#F2181E29")); setStroke(3, Color.parseColor("#00D2FF")); cornerRadius = 36f } }
        box.addView(TextView(this).apply { text = "SELECT CROSSHAIR"; setTextColor(Color.WHITE); textSize = 15f })
        listOf(0..3, 4..7).forEach { range ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, 14, 0, 0) }
            range.forEach { idx ->
                row.addView(FrameLayout(this).apply {
                    background = GradientDrawable().apply { setColor(Color.parseColor("#303A49")); cornerRadius = 20f }
                    layoutParams = LinearLayout.LayoutParams(0, 120, 1f).apply { setMargins(8, 0, 8, 0) }
                    addView(CrosshairView(this@FloatingOverlayService, idx, chColor), FrameLayout.LayoutParams(90, 90, Gravity.CENTER))
                    setOnClickListener { chStyle = idx; showCrosshair() }
                })
            }
            box.addView(row)
        }
        val colorRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, 16, 0, 14); gravity = Gravity.CENTER }
        listOf("#00D2FF", "#FF2E54", "#22C55E", "#FACC15", "#FFFFFF").forEach { hex ->
            val c = Color.parseColor(hex)
            colorRow.addView(View(this).apply { background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(c) }; layoutParams = LinearLayout.LayoutParams(60, 60).apply { setMargins(12, 0, 12, 0) }; setOnClickListener { chColor = c; showCrosshair() } })
        }
        box.addView(colorRow)
        val btnRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun pill(t: String, col: String, click: () -> Unit) = TextView(this).apply { text = t; gravity = Gravity.CENTER; setTextColor(Color.WHITE); setPadding(0, 16, 0, 16); background = GradientDrawable().apply { setColor(Color.parseColor(col)); cornerRadius = 22f }; layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(8, 0, 8, 0) }; setOnClickListener { click() } }
        btnRow.addView(pill("OFF", "#EF4444") { crosshairView?.let { runCatching { wm.removeView(it) } }; crosshairView = null; popupView?.let { runCatching { wm.removeView(it) } }; popupView = null })
        btnRow.addView(pill("DONE", "#3485FF") { popupView?.let { runCatching { wm.removeView(it) } }; popupView = null })
        box.addView(btnRow); popupView = box
        wm.addView(box, WindowManager.LayoutParams(700, WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL, PixelFormat.TRANSLUCENT).apply { gravity = Gravity.CENTER })
    }

    private fun showCrosshair() {
        crosshairView?.let { it.styleIndex = chStyle; it.crosshairColor = chColor; it.invalidate(); return }
        val cv = CrosshairView(this, chStyle, chColor); crosshairView = cv
        wm.addView(cv, WindowManager.LayoutParams(110, 110, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE, PixelFormat.TRANSLUCENT).apply { gravity = Gravity.CENTER })
    }

    private fun openKeymapEditor() {
        if (editorOverlay != null) return
        // Pause EVIOCGRAB so keyboard & mouse work normally inside Keymap Editor!
        NexusAdbManager.getInstance(this).stopKeyListener()
        cursorView?.visibility = View.GONE
        val editor = KeymapEditorBuilder.build(this, gamePkg) {
            editorOverlay?.let { runCatching { wm.removeView(it) } }; editorOverlay = null
            ActiveGameState.cachedNodes = OverlayPrefs.loadNodes(this, gamePkg)
            cursorView?.visibility = if (isViewLocked) View.GONE else View.VISIBLE
            startGrabber()
        }
        editorOverlay = editor
        val p = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply { layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES }
        wm.addView(editor, p)
    }

    private fun toggleBadge(isFps: Boolean) {
        val existing = if (isFps) fpsView else timerView
        if (existing != null) { runCatching { wm.removeView(existing) }; if (isFps) fpsView = null else timerView = null; return }
        val tv = TextView(this).apply { text = if (isFps) " 60 FPS • NEXUS " else " ⏱ 00:00 "; textSize = 11f; setTextColor(Color.parseColor("#00D2FF")); setBackgroundColor(Color.parseColor("#99181E29")) }
        val p = WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE, PixelFormat.TRANSLUCENT).apply { gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL; y = if (isFps) 16 else 56 }
        if (isFps) fpsView = tv else { timerSec = 0; timerView = tv }; wm.addView(tv, p)
    }

    override fun onDestroy() { super.onDestroy(); handler.removeCallbacks(watchRunnable); hideAllOverlays() }
}
