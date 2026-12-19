package com.nexus.gameplayer.service

import android.graphics.Rect
import android.os.Build
import android.util.DisplayMetrics
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Choreographer
import android.view.animation.OvershootInterpolator
import android.view.animation.AccelerateInterpolator
import java.util.Locale
import java.util.Date
import java.text.SimpleDateFormat
import android.graphics.Path
import android.animation.ObjectAnimator
import android.os.BatteryManager
import android.content.IntentFilter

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
    private fun safeAddView(v: View, lp: WindowManager.LayoutParams) { runCatching { wm.addView(v, lp) } }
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
    private var keymapHudView: View? = null
    @Volatile private var ramBoosting = false
    private var gameName = ""
    private var gamePkg = ""
    private var isOverlayVisible = false
    private var cachedCursorStyle = 0
    private var cachedSensCfg = com.nexus.gameplayer.data.SensitivityConfig()
    private var cachedDpiScale = 1.0f
    private var isViewLocked = false
    private var cursorX = 500f; private var cursorY = 300f
    private var lastAimSwipeMs = 0L
    private var chStyle = 0
    private var chColor = Color.parseColor("#00D2FF")
    private val handler = Handler(Looper.getMainLooper())
    private val macroExec = Executors.newCachedThreadPool()
    private val heldKeys = ConcurrentHashMap.newKeySet<String>()
    private var timerSec = 0
    private var viewDown = false
    private var viewCurX = 0f
    private var viewCurY = 0f
    private var smoothDx = 0f
    private var smoothDy = 0f
    private var pendDx = 0f
    private var pendDy = 0f
    private var lastCursorUiMs = 0L
    private val aimLockObj = Any()
    private var rawAccX = 0f
    private var rawAccY = 0f
    private var targetViewX = 0f
    private var targetViewY = 0f
    private var euroDx = 0f
    private var euroDy = 0f
    private var lastSentViewX = Int.MIN_VALUE
    private var lastSentViewFx = Float.NaN
    private var lastSentViewFy = Float.NaN
    private var lastAimInputMs = 0L
    @Volatile private var lastPressedKeyLabel = ""
    private val keyPointerMap = ConcurrentHashMap<String, Int>()

    private fun allocPid(key: String): Int {
        keyPointerMap[key]?.let { return it }
        val used = keyPointerMap.values.toSet()
        for (id in 3..9) {
            if (id !in used) { keyPointerMap[key] = id; return id }
        }
        return 3 + (abs(key.hashCode()) % 7)
    }

    private fun releasePid(key: String): Int = keyPointerMap.remove(key) ?: (3 + (abs(key.hashCode()) % 7))
    private var lastSentViewY = Int.MIN_VALUE
    private var lastFrameNs = 0L
    @Volatile private var aimLoopRunning = false
    @Volatile private var isFiring = false
    private var firePid = -1
    private var fireStartX = 0f; private var fireStartY = 0f
    private var fireCurX = 0f; private var fireCurY = 0f
    private var fireDragActive = false
    private var touchOverlayView: View? = null
    private val activeVisualTouches = ConcurrentHashMap<Int, Pair<Float, Float>>()
    @Volatile private var lastRightClickMs = 0L
    private val toggledHoldKeys = ConcurrentHashMap<String, Pair<Int, Pair<Float, Float>>>()

    private fun ensureViewFingerDown() {
        if (viewDown) return
        val vNode = ActiveGameState.cachedNodes.firstOrNull { it.kind == "VIEW" } ?: return
        val cx = vNode.x + 67f; val cy = vNode.y + 67f
        viewCurX = cx; viewCurY = cy; targetViewX = cx; targetViewY = cy; viewDown = true
        lastSentViewX = cx.toInt(); lastSentViewY = cy.toInt()
        InputInjector.down(1, cx, cy)
    }

    private fun resetViewFinger() {
        synchronized(aimLockObj) { rawAccX = 0f; rawAccY = 0f }
        euroDx = 0f; euroDy = 0f
        if (viewDown) {
            viewDown = false
            InputInjector.up(1, viewCurX, viewCurY)
        }
        if (isViewLocked) ensureViewFingerDown()
    }

    private fun resetJoystickFinger() {
        if (joyDown) {
            joyDown = false
            InputInjector.up(0, joyCurX, joyCurY)
        }
        updateJoystickContinuous()
    }

    private val aimFrameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!aimLoopRunning || !isViewLocked || !isOverlayVisible || editorOverlay != null) {
                aimLoopRunning = false
                return
            }
            val dtSec = if (lastFrameNs == 0L) 0.0083f else ((frameTimeNanos - lastFrameNs) / 1_000_000_000f).coerceIn(0.003f, 0.035f)
            lastFrameNs = frameTimeNanos

            val rdx: Float; val rdy: Float
            synchronized(aimLockObj) { rdx = rawAccX; rdy = rawAccY; rawAccX = 0f; rawAccY = 0f }

            val vNode = ActiveGameState.cachedNodes.firstOrNull { it.kind == "VIEW" }
            if (vNode != null) {
                val b = screenBounds()
                val cx = vNode.x + 67f; val cy = vNode.y + 67f
                if (!viewDown) {
                    viewCurX = cx; viewCurY = cy; targetViewX = cx; targetViewY = cy; viewDown = true
                    lastSentViewFx = cx; lastSentViewFy = cy
                    InputInjector.down(1, cx, cy)
                }

                val nowMs = System.currentTimeMillis()
                if (rdx != 0f || rdy != 0f) {
                    lastAimInputMs = nowMs
                    val cfg = cachedSensCfg
                    val sxScale = (cfg.sensX / 100f) * cachedDpiScale
                    val syScale = (cfg.sensY / 100f) * cachedDpiScale
                    val rawMag = kotlin.math.hypot(rdx.toDouble(), rdy.toDouble()).toFloat()
                    val accelMult = if (cfg.accelerationEnabled && rawMag > 4f) {
                        (1f + ((rawMag - 4f) / 35f) * (cfg.accelerationCurve - 1f)).coerceIn(1f, 2.5f)
                    } else 1f
                    val stepX: Float; val stepY: Float
                    if (!cachedUltraOn && !cfg.smoothMovement) {
                        stepX = rdx * (vNode.sensX / 120f) * sxScale * accelMult
                        stepY = rdy * (vNode.sensY / 120f) * syScale * accelMult
                    } else {
                        val mag = kotlin.math.hypot(rdx.toDouble(), rdy.toDouble()).toFloat()
                        if (cachedAimDeadzone > 0 && mag <= cachedAimDeadzone) {
                            stepX = 0f; stepY = 0f
                        } else {
                            val curveMult = when (cachedAimCurve) {
                                1 -> if (mag < 5f) 0.82f else 1.04f
                                2 -> if (mag > 11f) 1.22f else 0.98f
                                else -> 1.0f
                            }
                            val boost = (1f + cachedAimOffset / 125f).coerceIn(0.25f, 2.25f)
                            stepX = rdx * curveMult * (vNode.sensX / 120f) * boost * sxScale * accelMult
                            stepY = rdy * curveMult * (vNode.sensY / 120f) * boost * syScale * accelMult
                        }
                    }
                    targetViewX += stepX
                    targetViewY += stepY
                } else if (!isFiring && nowMs - lastAimInputMs > 130L) {
                    // Silent recenter ONLY when mouse is completely still -> always full runway ready!
                    val drift = kotlin.math.hypot((viewCurX - cx).toDouble(), (viewCurY - cy).toDouble())
                    if (drift > 90.0) {
                        InputInjector.up(1, viewCurX, viewCurY)
                        viewCurX = cx; viewCurY = cy; targetViewX = cx; targetViewY = cy
                        lastSentViewFx = cx; lastSentViewFy = cy
                        InputInjector.down(1, cx, cy)
                    }
                }

                val remX = targetViewX - viewCurX
                val remY = targetViewY - viewCurY
                val remDist = kotlin.math.hypot(remX.toDouble(), remY.toDouble()).toFloat()

                if (remDist > 0.04f) {
                    val prevX = viewCurX; val prevY = viewCurY
                    if (!cachedUltraOn || cachedAimSmooth <= 0 || remDist < 0.25f) {
                        viewCurX = targetViewX; viewCurY = targetViewY
                    } else {
                        val baseK = (92f - cachedAimSmooth * 0.78f).coerceIn(20f, 92f)
                        val flickK = if (remDist > 18f) (remDist - 18f) * 1.8f else 0f
                        val blend = (1.0 - kotlin.math.exp((-dtSec * (baseK + flickK)).toDouble())).toFloat().coerceIn(0.20f, 1.0f)
                        viewCurX += remX * blend
                        viewCurY += remY * blend
                    }

                    // Full-screen uninterrupted runway (zero nearby button presses since ACTION_MOVE never clicks!)
                    val minX = 24f; val maxX = b.width() - 24f
                    val minY = 24f; val maxY = b.height() - (if (activeDisplayId != Display.DEFAULT_DISPLAY) 88f else 24f)

                    if (viewCurX < minX || viewCurX > maxX || viewCurY < minY || viewCurY > maxY) {
                        val dStepX = (viewCurX - prevX).coerceIn(-120f, 120f)
                        val dStepY = (viewCurY - prevY).coerceIn(-120f, 120f)
                        val leftX = targetViewX - viewCurX; val leftY = targetViewY - viewCurY
                        viewCurX = cx + dStepX; viewCurY = cy + dStepY
                        targetViewX = viewCurX + leftX; targetViewY = viewCurY + leftY
                        lastSentViewFx = viewCurX; lastSentViewFy = viewCurY
                        InputInjector.recenter(1, cx, cy, viewCurX, viewCurY)
                    } else if (abs(viewCurX - lastSentViewFx) >= 0.2f || abs(viewCurY - lastSentViewFy) >= 0.2f) {
                        lastSentViewFx = viewCurX; lastSentViewFy = viewCurY
                        InputInjector.move(1, viewCurX, viewCurY)
                    }
                }
            }
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    private fun startAimLoop() {
        handler.post {
            if (!aimLoopRunning) {
                aimLoopRunning = true
                lastFrameNs = 0L
                Choreographer.getInstance().postFrameCallback(aimFrameCallback)
            }
        }
    }

    private fun stopAimLoop() {
        aimLoopRunning = false
        handler.post { Choreographer.getInstance().removeFrameCallback(aimFrameCallback) }
    }
    @Volatile private var cachedMouseSens = 1.5f
    @Volatile private var cachedPollMs = 4L
    @Volatile private var cachedUltraOn = true
    @Volatile private var cachedAimOffset = 0
    @Volatile private var cachedAimSmooth = 45
    @Volatile private var cachedAimDeadzone = 2
    @Volatile private var cachedAimCurve = 1

    private fun loadCachedSettings() {
        val prefs = getSharedPreferences("nexus_settings", MODE_PRIVATE)
        cachedCursorStyle = prefs.getInt("cursor_style", 0)
        cachedSensCfg = com.nexus.gameplayer.data.SensitivityPrefs.load(this)
        cachedDpiScale = (resources.displayMetrics.densityDpi / 420f).coerceIn(0.65f, 1.85f)
        cachedMouseSens = prefs.getFloat("mouse_sens", 1.5f)
        cachedPollMs = prefs.getLong("poll_ms", 4L)
        cachedUltraOn = prefs.getBoolean("ultra_smooth", true)
        cachedAimOffset = prefs.getInt("aim_sens_offset", 0)
        cachedAimSmooth = prefs.getInt("aim_smooth", 45)
        cachedAimDeadzone = prefs.getInt("aim_deadzone", 2)
        cachedAimCurve = prefs.getInt("aim_curve", 1)
    }
    private var joyDown = false
    private var joyCurX = 0f
    private var joyCurY = 0f
    private val activeKeyCoords = ConcurrentHashMap<String, Pair<Float, Float>>()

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
                        // handled by updateJoystickContinuous()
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
                if (!isOverlayVisible || gamePkg != matchedGame.packageName) activateForGame(matchedGame.name, matchedGame.packageName) else if (NexusAdbManager.getInstance(this@FloatingOverlayService).isEngineReady && !NexusAdbManager.getInstance(this@FloatingOverlayService).isListening) startInputCapture()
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
        if (!::wm.isInitialized) wm = getSystemService(WINDOW_SERVICE) as WindowManager
        InputInjector.attachAdb(this) { ok -> if (ok) handler.post { com.nexus.gameplayer.adb.AdbState.isActivated = true } }
        startForegroundNotif("Nexus Engine Running • Auto-detect active")
        val reqPkg = intent?.getStringExtra("GAME_PKG")
        val reqName = intent?.getStringExtra("GAME_NAME")
        if (!reqPkg.isNullOrBlank() && !reqName.isNullOrBlank()) { activateForGame(reqName, reqPkg); if (intent.getBooleanExtra("SHOW_LAUNCH_ANIM", false)) showLaunchAnimation(reqName) }
        handler.removeCallbacks(watchRunnable); handler.postDelayed(watchRunnable, 1000L)
        handler.removeCallbacks(joyLoop); handler.postDelayed(joyLoop, 130L)
        return START_STICKY
    }

    private fun keysMatch(saved: String, incoming: String): Boolean {
        val s = saved.trim(); val inc = incoming.trim()
        if (s.equals(inc, true)) return true
        if ((s.equals("R-Ctrl", true) && (inc == "CTRL_RIGHT" || inc == "RIGHTCTRL")) ||
            (s.equals("L-Ctrl", true) && (inc == "CTRL_LEFT" || inc == "LEFTCTRL")) ||
            (s.equals("R-Alt", true) && (inc == "ALT_RIGHT" || inc == "RIGHTALT")) ||
            (s.equals("L-Alt", true) && (inc == "ALT_LEFT" || inc == "LEFTALT")) ||
            (s.equals("CTRL_RIGHT", true) && inc == "RIGHTCTRL") ||
            (s.equals("CTRL_LEFT", true) && inc == "LEFTCTRL")) return true
        return false
    }

    private var activeDisplayId = Display.DEFAULT_DISPLAY

    private fun refreshDisplayWindowManager() {
        runCatching {
            val dm = getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
            val ext = dm.displays.firstOrNull {
                it.displayId != Display.DEFAULT_DISPLAY && it.state == Display.STATE_ON
            }
            val targetId = ext?.displayId ?: Display.DEFAULT_DISPLAY
            activeDisplayId = targetId
            wm = if (ext != null) {
                val dCtx = createDisplayContext(ext)
                val uiCtx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    dCtx.createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)
                } else {
                    dCtx
                }
                uiCtx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            } else {
                getSystemService(Context.WINDOW_SERVICE) as WindowManager
            }
            InputInjector.setDisplayId(targetId)
        }.onFailure {
            activeDisplayId = Display.DEFAULT_DISPLAY
            wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
            InputInjector.setDisplayId(Display.DEFAULT_DISPLAY)
        }
    }

    private fun screenBounds(): Rect {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            wm.maximumWindowMetrics.bounds
        } else {
            val dm = DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealMetrics(dm)
            Rect(0, 0, dm.widthPixels, dm.heightPixels)
        }
    }

    private fun showNexusCursor() {
        if (cursorView != null) return
        val b = screenBounds()
        cursorX = b.width() / 2f; cursorY = b.height() / 2f
        val cv = object : View(this) {
            private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#00D2FF"); style = Paint.Style.FILL }
            private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.STROKE; strokeWidth = 3f }
            private val path = Path().apply { moveTo(4f, 4f); lineTo(4f, 44f); lineTo(16f, 34f); lineTo(26f, 48f); lineTo(33f, 44f); lineTo(23f, 30f); lineTo(38f, 30f); close() }
            override fun onDraw(c: Canvas) {
                val st = cachedCursorStyle
                fill.color = when (st) { 1 -> Color.parseColor("#22C55E"); 2 -> Color.parseColor("#EF4444"); 3 -> Color.WHITE; else -> Color.parseColor("#00D2FF") }
                c.save(); c.scale(width / 52f, height / 56f); c.drawPath(path, fill); c.drawPath(path, stroke); c.restore()
            }
        }
        val p = WindowManager.LayoutParams(
            ((getSharedPreferences("nexus_settings", MODE_PRIVATE).getInt("cursor_size", 24) * 2.2f).toInt().coerceIn(32, 96)), ((getSharedPreferences("nexus_settings", MODE_PRIVATE).getInt("cursor_size", 24) * 2.4f).toInt().coerceIn(34, 104)), WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) { layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) { layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) { fitInsetsTypes = 0; fitInsetsSides = 0 }
            x = cursorX.toInt(); y = cursorY.toInt()
        }
        cursorView = cv; cursorParams = p; runCatching { safeAddView(cv, p) }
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
            cursorHider = hider; safeAddView(hider, p)
        } else if (!hide && cursorHider != null) {
            runCatching { wm.removeView(cursorHider) }; cursorHider = null
        }
    }

    private fun activateForGame(name: String, pkg: String) {
        hideAllOverlays(killRemote = false)
        gameName = name; gamePkg = pkg; isOverlayVisible = true; isViewLocked = false; isFiring = false; stopAimLoop()
        ActiveGameState.currentPkg = gamePkg; ActiveGameState.cachedNodes = OverlayPrefs.loadNodes(this, gamePkg); ActiveGameState.isRunning = true
        refreshDisplayWindowManager()
        loadCachedSettings()
        InputInjector.attachAdb(this) { ok ->
            val engineOk = ok || NexusAdbManager.getInstance(this).isEngineReady
            handler.post {
                if (!isOverlayVisible) return@post
                if (!engineOk) {
                    startForegroundNotif("ADB Not Connected • Enable Wireless Debugging")
                    showEdgeTab()
                    Toast.makeText(this, "ADB Not Connected! Enable Wireless Debugging & Activate in Nexus.", Toast.LENGTH_LONG).show()
                    return@post
                }
                com.nexus.gameplayer.adb.AdbState.isActivated = true
                startForegroundNotif("Playing $gameName • Nexus Engine Active")
                InputInjector.setDisplayId(activeDisplayId)
                showEdgeTab(); showNexusCursor(); refreshKeymapHud(); refreshTouchOverlay(); bringCursorToTop()
                startInputCapture()
            }
        }
    }

    private fun startInputCapture() {
        NexusAdbManager.getInstance(this).startInputListener(
            onKey = { key, isDown ->
                if (editorOverlay != null) {
                    if (isDown && NodeConfigPanel.onConfigKey != null) {
                        handler.post { NodeConfigPanel.onConfigKey?.invoke(key) }
                        return@startInputListener
                    }
                    if (key == "Mouse-L") {
                        if (isDown) { heldKeys.add("Mouse-L"); InputInjector.down(2, cursorX, cursorY) }
                        else { heldKeys.remove("Mouse-L"); InputInjector.up(2, cursorX, cursorY) }
                    } else if (isDown) {
                        handler.post { KeymapEditorBuilder.onExternalKey?.invoke(key) }
                    }
                    return@startInputListener
                }
                
                if (isDown) {
                    lastPressedKeyLabel = key
                    if (!heldKeys.add(key)) return@startInputListener
                    updateJoystickContinuous()
                    handleKeyDown(key)
                } else {
                    heldKeys.remove(key)
                    updateJoystickContinuous()
                    handleKeyUp(key)
                }
            },
            onMouseMove = { dx, dy ->
                val b = screenBounds()
                if (!isViewLocked) {
                    if (abs(dx) > 100 || abs(dy) > 100) return@startInputListener
                    if (System.currentTimeMillis() - lastRightClickMs < 35L) return@startInputListener
                    val ptrMult = (cachedSensCfg.pointerSpeed / 50f).coerceIn(0.2f, 2.5f) * cachedMouseSens
                    cursorX = (cursorX + dx * ptrMult).coerceIn(0f, b.width().toFloat())
                    val dexSafeY = if (activeDisplayId != Display.DEFAULT_DISPLAY) 64f else 0f
                    cursorY = (cursorY + dy * ptrMult).coerceIn(0f, (b.height() - dexSafeY).coerceAtLeast(100f))
                    if (heldKeys.contains("Mouse-L")) {
                        InputInjector.move(2, cursorX, cursorY)
                    }
                    val nowUi = System.currentTimeMillis()
                    if (nowUi - lastCursorUiMs >= 8L) {
                        lastCursorUiMs = nowUi
                        handler.post {
                            cursorParams?.let {
                                it.x = cursorX.toInt()
                                it.y = cursorY.toInt()
                                cursorView?.let { v -> runCatching { wm.updateViewLayout(v, it) } }
                            }
                        }
                    }
                } else {
                    if (abs(dx) > 220 || abs(dy) > 220) return@startInputListener
                    synchronized(aimLockObj) {
                        rawAccX += dx
                        rawAccY += dy
                    }
                }
            },
            onMouseWheel = { delta ->
                if (editorOverlay != null) return@startInputListener
                val sc = ActiveGameState.cachedNodes.firstOrNull { it.kind == "SCROLL" } ?: return@startInputListener
                InputInjector.injectSwipe(sc.x + 67f, sc.y + 67f, sc.x + 67f, sc.y + 67f + if (delta > 0) -140f else 140f, 80)
            },
            onStatus = { }
        )
    }

    private fun toggleMouseLock() {
        isViewLocked = !isViewLocked
        synchronized(aimLockObj) { rawAccX = 0f; rawAccY = 0f }
        euroDx = 0f; euroDy = 0f; smoothDx = 0f; smoothDy = 0f; pendDx = 0f; pendDy = 0f
        if (isViewLocked) {
            ensureViewFingerDown()
            startAimLoop()
        } else {
            isFiring = false
            stopAimLoop()
            if (viewDown) {
                viewDown = false
                InputInjector.up(1, viewCurX, viewCurY)
            }
        }
        handler.post {
            if (!isViewLocked) {
                val b = screenBounds()
                cursorX = b.width() / 2f; cursorY = b.height() / 2f
                cursorParams?.let { it.x = cursorX.toInt(); it.y = cursorY.toInt(); cursorView?.let { v -> runCatching { wm.updateViewLayout(v, it) } } }
            }
            cursorView?.visibility = if (isViewLocked) View.GONE else View.VISIBLE
            if (isViewLocked) {
                if (lockBadge == null) {
                    val tv = TextView(this).apply { text = " 🎯 AIM LOCK ON "; textSize = 10f; setTextColor(Color.WHITE); setBackgroundColor(Color.parseColor("#CC7C3AED")) }
                    lockBadge = tv
                    safeAddView(tv, WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE, PixelFormat.TRANSLUCENT).apply { gravity = Gravity.TOP or Gravity.END; x = 18; y = 16 })
                }
            } else {
                lockBadge?.let { runCatching { wm.removeView(it) } }; lockBadge = null
            }
        }
    }

    private fun handleKeyDown(keyName: String) {
        val nodes = ActiveGameState.cachedNodes
        val viewNode = nodes.firstOrNull { it.kind == "VIEW" }
        if (viewNode != null && keysMatch(viewNode.label, keyName)) { toggleMouseLock(); return }
        if (viewNode != null && viewNode.resetViewKey != "Empty" && keysMatch(viewNode.resetViewKey, keyName)) { resetViewFinger(); return }
        if (!isViewLocked) {
            if (keyName == "Mouse-R") { lastRightClickMs = System.currentTimeMillis(); return }
            if (keyName == "Mouse-L") { InputInjector.down(2, cursorX, cursorY); return }
        }
        val macro = nodes.firstOrNull { it.kind == "MACRO" && keysMatch(it.label, keyName) }
        if (macro != null) {
            macroExec.execute {
                runCatching {
                    val mpid = allocPid("MACRO_${macro.label}")
                    repeat(macro.macroRepeat) {
                        if (macro.macroTermKey != "Empty" && heldKeys.any { keysMatch(macro.macroTermKey, it) }) return@execute
                        InputInjector.injectTap(macro.x + 67f, macro.y + 67f, mpid)
                        Thread.sleep(macro.macroDelayMs.toLong().coerceAtLeast(15L))
                    }
                    releasePid("MACRO_${macro.label}")
                }
            }
            return
        }
        val m = nodes.firstOrNull { it.kind != "JOYSTICK" && it.kind != "VIEW" && keysMatch(it.label, keyName) } ?: return
        val cx = m.x + 67f; val cy = m.y + 67f
        val pid = allocPid(keyName)
        if (m.resetView) resetViewFinger()
        if (m.resetJoy) resetJoystickFinger()
        if (m.switchMouse) toggleMouseLock()

        if (isViewLocked && keyName == "Mouse-L" && m.touchMode == "Press") {
            isFiring = true
            if (!viewDown) ensureViewFingerDown()
            activeKeyCoords[keyName] = cx to cy
            InputInjector.down(pid, cx, cy)
            return
        }

        val dur = m.tapDuration.toLong().coerceIn(0L, 500L)
        val interval = m.tapInterval.toLong().coerceIn(10L, 500L)
        when {
            m.kind == "SWIPE" -> InputInjector.injectSwipe(cx, cy, m.endX + 36f, m.endY + 36f, m.swipeSpeed, pid)
            m.touchMode == "Tap" -> macroExec.execute {
                runCatching {
                    if (dur > 0L) Thread.sleep(dur)
                    InputInjector.down(pid, cx, cy); Thread.sleep(28L); InputInjector.up(pid, cx, cy)
                    releasePid(keyName)
                }
            }
            m.touchMode == "Down/Up Tap" -> macroExec.execute {
                runCatching { InputInjector.down(pid, cx, cy); Thread.sleep(dur.coerceAtLeast(25L)); InputInjector.up(pid, cx, cy) }
            }
            m.touchMode == "Up Trigger" -> {}
            m.touchMode == "Crazy Tap" -> macroExec.execute {
                runCatching {
                    val holdMs = dur.coerceIn(12L, 80L)
                    while (heldKeys.contains(keyName) && isOverlayVisible) {
                        InputInjector.down(pid, cx, cy); Thread.sleep(holdMs); InputInjector.up(pid, cx, cy)
                        if (!heldKeys.contains(keyName)) break
                        Thread.sleep(interval)
                    }
                    releasePid(keyName)
                }
            }
            m.touchMode == "Hold" -> {
                val existing = toggledHoldKeys.remove(keyName)
                if (existing != null) {
                    InputInjector.up(existing.first, existing.second.first, existing.second.second)
                    releasePid(keyName)
                } else {
                    toggledHoldKeys[keyName] = pid to (cx to cy)
                    InputInjector.down(pid, cx, cy)
                }
            }
            else -> { activeKeyCoords[keyName] = cx to cy; InputInjector.down(pid, cx, cy) }
        }
    }

    private fun updateJoystickContinuous() {
        val joy = ActiveGameState.cachedNodes.firstOrNull { it.kind == "JOYSTICK" } ?: return
        var dx = 0f; var dy = 0f
        val dist = (joy.radius * 0.65f).coerceIn(70f, 180f)
        if (heldKeys.any { keysMatch(joy.keyUp, it) }) dy -= dist
        if (heldKeys.any { keysMatch(joy.keyDown, it) }) dy += dist
        if (heldKeys.any { keysMatch(joy.keyLeft, it) }) dx -= dist
        if (heldKeys.any { keysMatch(joy.keyRight, it) }) dx += dist
        val cx = joy.x + (joy.radius / 2f) + 25f
        val cy = joy.y + (joy.radius / 2f) + 25f
        if (dx != 0f || dy != 0f) {
            if (!joyDown) {
                joyDown = true; joyCurX = cx; joyCurY = cy
                InputInjector.down(0, cx, cy)
            }
            joyCurX = cx + dx; joyCurY = cy + dy
            InputInjector.move(0, joyCurX, joyCurY)
        } else if (joyDown) {
            joyDown = false
            InputInjector.up(0, joyCurX, joyCurY)
        }
    }

    private fun handleKeyUp(keyName: String) {
        if (!isViewLocked) {
            if (keyName == "Mouse-R") { lastRightClickMs = System.currentTimeMillis(); return }
            if (keyName == "Mouse-L") { InputInjector.up(2, cursorX, cursorY); return }
        }
        activeKeyCoords.remove(keyName)?.let { InputInjector.up(releasePid(keyName), it.first, it.second) }
        if (keyName == "Mouse-L") { isFiring = false }
        val m = ActiveGameState.cachedNodes.firstOrNull { it.kind != "JOYSTICK" && it.kind != "VIEW" && keysMatch(it.label, keyName) } ?: return
        if (m.touchMode == "Down/Up Tap" || m.touchMode == "Up Trigger") {
            val cx = m.x + 67f; val cy = m.y + 67f; val pid = allocPid(keyName)
            val dur = m.tapDuration.toLong().coerceIn(20L, 400L)
            macroExec.execute { runCatching { InputInjector.down(pid, cx, cy); Thread.sleep(dur); InputInjector.up(pid, cx, cy); releasePid(keyName) } }
        }
    }

    private fun hideAllOverlays(killRemote: Boolean = true) {
        isOverlayVisible = false; isViewLocked = false; isFiring = false; stopAimLoop(); heldKeys.clear()
        ActiveGameState.isRunning = false; NexusAdbManager.getInstance(this).stopKeyListener(killRemote)
        listOf(edgeTab, sidebarView, popupView, editorOverlay, crosshairView, cursorView, cursorHider, lockBadge, fpsView, timerView, lockView, keymapHudView, touchOverlayView).forEach { it?.let { v -> runCatching { wm.removeView(v) } } }
        edgeTab = null; sidebarView = null; popupView = null; editorOverlay = null; crosshairView = null; cursorView = null; cursorHider = null; lockBadge = null; fpsView = null; timerView = null; lockView = null; keymapHudView = null; touchOverlayView = null
        startForegroundNotif("Nexus Engine Standby • Launch any added game")
    }

    private fun getForegroundPackage(): String? = try {
        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val now = System.currentTimeMillis(); val events = usm.queryEvents(now - 60_000L, now); val ev = UsageEvents.Event(); var lastPkg: String? = null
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
        val wrap = FrameLayout(this)
        val visualBar = View(this).apply {
            background = GradientDrawable().apply { setColor(Color.parseColor("#CC1B2432")); setStroke(4, Color.parseColor("#00D2FF")); cornerRadius = 24f }
        }
        val barGravity = when (edge) {
            "RIGHT" -> Gravity.END or Gravity.CENTER_VERTICAL
            "TOP" -> Gravity.TOP or Gravity.CENTER_HORIZONTAL
            "BOTTOM" -> Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            else -> Gravity.START or Gravity.CENTER_VERTICAL
        }
        wrap.addView(visualBar, FrameLayout.LayoutParams(if (isHoriz) 130 else 24, if (isHoriz) 24 else 130, barGravity))
        val p = WindowManager.LayoutParams(
            if (isHoriz) 220 else 68, if (isHoriz) 68 else 220,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT
        ).apply {
            gravity = when (edge) { "RIGHT" -> Gravity.TOP or Gravity.END; "TOP" -> Gravity.TOP or Gravity.START; "BOTTOM" -> Gravity.BOTTOM or Gravity.START; else -> Gravity.TOP or Gravity.START }
            x = if (isHoriz) 320 else 0; y = if (isHoriz) 0 else 320
        }
        var initPos = 0; var touchStart = 0f
        wrap.setOnTouchListener { _, e ->
            val raw = if (isHoriz) e.rawX else e.rawY
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { initPos = if (isHoriz) p.x else p.y; touchStart = raw; true }
                MotionEvent.ACTION_MOVE -> { val v = initPos + (raw - touchStart).toInt(); if (isHoriz) p.x = v else p.y = v; wm.updateViewLayout(wrap, p); true }
                MotionEvent.ACTION_UP -> { if (abs(raw - touchStart) < 18) toggleSidebar(); true }
                else -> false
            }
        }
        edgeTab = wrap; runCatching { safeAddView(wrap, p) }; bringCursorToTop()
    }

    private fun toggleSidebar() {
        if (sidebarView != null) { runCatching { wm.removeView(sidebarView) }; sidebarView = null; return }
        val card = SidebarCardBuilder.build(this, gameName, ::handleToolAction) { toggleSidebar() }
        sidebarView = card
        safeAddView(card, WindowManager.LayoutParams(740, WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL, PixelFormat.TRANSLUCENT).apply { gravity = Gravity.CENTER_VERTICAL or Gravity.START; x = 36 })
        bringCursorToTop()
    }

    private fun handleToolAction(action: String) {
        toggleSidebar()
        when (action) {
            "Edit Keymap" -> openKeymapEditor()
            "Crosshair" -> openCrosshairPicker()
            "Recoil" -> openRecoilPopup()
            "FPS Monitor" -> openFpsConfig()
            "Game Timer" -> toggleBadge(false)
            "Keymap Slots" -> openKeymapSlots()
            "Settings" -> openBasicSettings()
            "Touch Lock" -> showTouchLock()
            "RAM Boost" -> runRamBoost(silent = false)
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
        safeAddView(box, WindowManager.LayoutParams(620, WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL, PixelFormat.TRANSLUCENT).apply { gravity = Gravity.CENTER })
    }

    private fun showTouchLock() {
        if (lockView != null) return
        val v = TextView(this).apply {
            text = "TOUCH LOCKED\n(Double Tap to Unlock)"; gravity = Gravity.CENTER; setTextColor(Color.WHITE); setBackgroundColor(Color.parseColor("#B3000000"))
            var lastTap = 0L; setOnClickListener { val now = System.currentTimeMillis(); if (now - lastTap < 400) { runCatching { wm.removeView(lockView) }; lockView = null; keymapHudView = null; touchOverlayView = null }; lastTap = now }
        }
        lockView = v; safeAddView(v, WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, 0, PixelFormat.TRANSLUCENT))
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
        safeAddView(box, WindowManager.LayoutParams(700, WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL, PixelFormat.TRANSLUCENT).apply { gravity = Gravity.CENTER }); bringCursorToTop()
    }

    private fun showCrosshair() {
        crosshairView?.let { it.styleIndex = chStyle; it.crosshairColor = chColor; it.invalidate(); bringCursorToTop(); return }
        val cv = CrosshairView(this, chStyle, chColor); crosshairView = cv
        val b = screenBounds()
        val sz = 120
        val p = WindowManager.LayoutParams(
            sz, sz,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (b.width() - sz) / 2
            y = (b.height() - sz) / 2
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) { layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) { layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) { fitInsetsTypes = 0; fitInsetsSides = 0 }
        }
        runCatching { safeAddView(cv, p) }
        bringCursorToTop()
    }

    private fun bringCursorToTop() {
        val cv = cursorView ?: return
        val cp = cursorParams ?: return
        runCatching { wm.removeView(cv) }
        runCatching { safeAddView(cv, cp) }
    }

    private fun refreshTouchOverlay() {
        val show = getSharedPreferences("nexus_settings", MODE_PRIVATE).getBoolean("show_touch", false)
        if (!show || !isOverlayVisible) {
            InputInjector.onTouchVisual = null; activeVisualTouches.clear()
            touchOverlayView?.let { runCatching { wm.removeView(it) } }; touchOverlayView = null; return
        }
        if (touchOverlayView == null) {
            val v = object : View(this) {
                private val outer = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#8800D2FF"); style = Paint.Style.STROKE; strokeWidth = 4f }
                private val inner = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#CC00D2FF"); style = Paint.Style.FILL }
                override fun onDraw(canvas: Canvas) { activeVisualTouches.values.forEach { (x, y) -> canvas.drawCircle(x, y, 28f, outer); canvas.drawCircle(x, y, 10f, inner) } }
            }
            val b = screenBounds()
            val tp = WindowManager.LayoutParams(b.width(), b.height(), WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.TRANSLUCENT).apply {
                gravity = Gravity.TOP or Gravity.START; x = 0; y = 0; if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) { layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) { layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES }; if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) { fitInsetsTypes = 0; fitInsetsSides = 0 }
            }
            touchOverlayView = v; runCatching { safeAddView(v, tp) }; bringCursorToTop()
        }
        InputInjector.onTouchVisual = { action, id, x, y ->
            if (action == 2) activeVisualTouches.remove(id) else activeVisualTouches[id] = x to y
            handler.post { touchOverlayView?.invalidate() }
        }
    }

    private fun applyFpsStyle() {
        val tv = fpsView ?: return
        val prefs = getSharedPreferences("nexus_settings", MODE_PRIVATE)
        val col = Color.parseColor(prefs.getString("hud_color", "#00D2FF") ?: "#00D2FF")
        val sz = prefs.getInt("hud_size", 11).toFloat()
        val bgAlpha = (prefs.getInt("hud_bg_alpha", 85) * 255 / 100).coerceIn(0, 255)
        tv.setTextColor(col)
        tv.textSize = sz
        tv.background = GradientDrawable().apply {
            setColor(Color.argb(bgAlpha, 15, 23, 42))
            setStroke(if (bgAlpha > 10) 2 else 0, col)
            cornerRadius = 20f
        }
    }

    private fun openFpsConfig() {
        popupView?.let { runCatching { wm.removeView(it) } }; popupView = null
        val panel = FpsConfigPanel.build(
            this,
            isEnabled = fpsView != null,
            onToggleHud = { enable ->
                if (enable && fpsView == null) toggleBadge(true)
                else if (!enable && fpsView != null) toggleBadge(true)
            },
            onChanged = { applyFpsStyle() }
        ) { popupView?.let { runCatching { wm.removeView(it) } }; popupView = null }
        popupView = panel
        val b = screenBounds()
        val p = WindowManager.LayoutParams(
            b.width(), b.height(),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START; x = 0; y = 0; if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) { layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) { layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES }; if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) { fitInsetsTypes = 0; fitInsetsSides = 0 } }
        safeAddView(panel, p); bringCursorToTop()
    }

    private fun openKeymapSlots() {
        popupView?.let { runCatching { wm.removeView(it) } }; popupView = null
        val panel = KeymapSlotsPanel.build(this, gamePkg, onApplied = { ActiveGameState.cachedNodes = OverlayPrefs.loadNodes(this, gamePkg); refreshKeymapHud() }) {
            popupView?.let { runCatching { wm.removeView(it) } }; popupView = null
        }
        popupView = panel
        val b = screenBounds()
        val p = WindowManager.LayoutParams(b.width(), b.height(), WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.TOP or Gravity.START; x = 0; y = 0; if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) { layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) { layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES }; if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) { fitInsetsTypes = 0; fitInsetsSides = 0 }
        }
        safeAddView(panel, p); bringCursorToTop()
    }

    private fun showLaunchAnimation(name: String) {
        handler.post {
            runCatching {
                val b = screenBounds()
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                    setPadding(56, 36, 56, 32)
                    background = GradientDrawable().apply {
                        setColor(Color.parseColor("#EB091224"))
                        setStroke(4, Color.parseColor("#00D2FF"))
                        cornerRadius = 44f
                    }
                    alpha = 0f; scaleX = 0.65f; scaleY = 0.65f; translationY = 120f
                }
                val rocketBadge = TextView(this).apply {
                    text = "▲"; setTextColor(Color.parseColor("#00D2FF")); textSize = 26f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#2600D2FF")); setStroke(3, Color.parseColor("#00D2FF")) }
                    layoutParams = LinearLayout.LayoutParams(92, 92).apply { bottomMargin = 14 }
                }
                card.addView(rocketBadge)
                card.addView(TextView(this).apply {
                    text = "NEXUS BOOST UP"; setTextColor(Color.parseColor("#00D2FF")); textSize = 18f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.12f
                })
                card.addView(TextView(this).apply {
                    text = "$name  •  INFINITE AIM & 0ms TOUCH"; setTextColor(Color.WHITE); textSize = 12f; setPadding(0, 6, 0, 18)
                })
                val barBg = FrameLayout(this).apply {
                    background = GradientDrawable().apply { setColor(Color.parseColor("#1E293B")); cornerRadius = 14f }
                    layoutParams = LinearLayout.LayoutParams(460, 10)
                }
                val barFill = View(this).apply {
                    background = GradientDrawable().apply { setColor(Color.parseColor("#00D2FF")); cornerRadius = 14f }
                    layoutParams = FrameLayout.LayoutParams(460, 10); pivotX = 0f; scaleX = 0f
                }
                barBg.addView(barFill); card.addView(barBg)

                val lp = WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT
                ).apply { gravity = Gravity.CENTER; if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) { layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) { layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES } }
                runCatching { safeAddView(card, lp) }

                // Phase 1: Pop up into center
                card.animate().alpha(1f).scaleX(1f).scaleY(1f).translationY(0f).setDuration(380L).setInterpolator(OvershootInterpolator(1.2f)).start()
                ObjectAnimator.ofFloat(barFill, "scaleX", 0f, 1f).setDuration(1450L).start()
                ObjectAnimator.ofFloat(rocketBadge, "translationY", 0f, -14f, 0f).setDuration(900L).start()

                // Phase 2: Boost UP from Center straight to Top of screen!
                handler.postDelayed({
                    card.animate()
                        .translationY(-(b.height() * 0.52f))
                        .scaleX(0.84f).scaleY(1.10f).alpha(0f)
                        .setDuration(680L)
                        .setInterpolator(AccelerateInterpolator(1.8f))
                        .withEndAction { runCatching { wm.removeView(card) } }
                        .start()
                }, 1750L)
            }
        }
    }

    private fun openBasicSettings() {
        popupView?.let { runCatching { wm.removeView(it) } }; popupView = null
        val panel = BasicSettingsPanel.build(this, onChanged = { applySettingsLive() }) {
            popupView?.let { runCatching { wm.removeView(it) } }; popupView = null
        }
        popupView = panel
        val b = screenBounds()
        val p = WindowManager.LayoutParams(
            b.width(), b.height(),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START; x = 0; y = 0
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) { layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) { layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) { fitInsetsTypes = 0; fitInsetsSides = 0 }
        }
        safeAddView(panel, p); bringCursorToTop()
    }

    private fun refreshKeymapHud() {
        keymapHudView?.let { runCatching { wm.removeView(it) } }; keymapHudView = null; touchOverlayView = null
        val alphaPct = getSharedPreferences("nexus_settings", MODE_PRIVATE).getInt("keymap_alpha", 0)
        if (alphaPct <= 0 || !isOverlayVisible) return
        val nodes = ActiveGameState.cachedNodes
        if (nodes.isEmpty()) return
        val hud = object : View(this) {
            private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#111827"); style = Paint.Style.FILL }
            private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#00D2FF"); style = Paint.Style.STROKE; strokeWidth = 2.5f }
            private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 24f; textAlign = Paint.Align.CENTER; isFakeBoldText = true }
            override fun onDraw(canvas: Canvas) {
                nodes.forEach { n ->
                    val r = if (n.kind == "JOYSTICK") n.radius / 2f else 36f
                    val cx = n.x + r + 25f; val cy = n.y + r + 25f
                    canvas.drawCircle(cx, cy, r, fill)
                    canvas.drawCircle(cx, cy, r, stroke)
                    canvas.drawText(n.label, cx, cy + 9f, txt)
                }
            }
        }.apply { alpha = alphaPct / 100f }
        val b = screenBounds()
        val hp = WindowManager.LayoutParams(
            b.width(), b.height(),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START; x = 0; y = 0
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) { layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) { layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) { fitInsetsTypes = 0; fitInsetsSides = 0 }
        }
        keymapHudView = hud
        runCatching { safeAddView(hud, hp) }
        bringCursorToTop()
    }

    private fun applySettingsLive() {
        loadCachedSettings()
        val prefs = getSharedPreferences("nexus_settings", MODE_PRIVATE)
        val sz = (prefs.getInt("cursor_size", 24) * 2.2f).toInt().coerceIn(32, 96)
        cursorParams?.let {
            it.width = sz; it.height = sz
            cursorView?.let { v -> v.invalidate(); runCatching { wm.updateViewLayout(v, it) } }
        refreshKeymapHud()
        }
    }

    private fun openKeymapEditor() {
        if (editorOverlay != null) return
        keymapHudView?.let { runCatching { wm.removeView(it) } }; keymapHudView = null
        val editor = KeymapEditorBuilder.build(this, gamePkg) { editorOverlay?.let { runCatching { wm.removeView(it) } }; editorOverlay = null; heldKeys.clear(); isViewLocked = false; isFiring = false; stopAimLoop(); ActiveGameState.cachedNodes = OverlayPrefs.loadNodes(this, gamePkg); cursorView?.visibility = View.VISIBLE; refreshKeymapHud(); bringCursorToTop() }
        editorOverlay = editor
        editor.fitsSystemWindows = false
        editor.setPadding(0, 0, 0, 0)
        val b = screenBounds()
        val p = WindowManager.LayoutParams(
            b.width(), b.height(),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0; y = 0
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) { layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) { layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) { fitInsetsTypes = 0; fitInsetsSides = 0 }
        }
        safeAddView(editor, p); bringCursorToTop()
    }

    private fun toggleBadge(isFps: Boolean) {
        val existing = if (isFps) fpsView else timerView
        if (existing != null) { runCatching { wm.removeView(existing) }; if (isFps) fpsView = null else timerView = null; return }
        val prefs = getSharedPreferences("nexus_settings", MODE_PRIVATE)
        val accentHex = prefs.getString("hud_color", "#00D2FF") ?: "#00D2FF"
        val tv = TextView(this).apply {
            text = if (isFps) " 60 FPS • NEXUS " else " ⏱ 00:00 "; textSize = 11f; setPadding(18, 8, 18, 8)
            setTextColor(Color.parseColor(accentHex)); setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply { setColor(Color.parseColor("#D90F172A")); setStroke(2, Color.parseColor(accentHex)); cornerRadius = 20f }
        }
        val p = WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT).apply { gravity = Gravity.TOP or Gravity.START; x = 340; y = if (isFps) 20 else 76 }
        var ix = 0; var iy = 0; var sx = 0f; var sy = 0f; var moved = false
        tv.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { ix = p.x; iy = p.y; sx = e.rawX; sy = e.rawY; moved = false; true }
                MotionEvent.ACTION_MOVE -> { val ddx = e.rawX - sx; val ddy = e.rawY - sy; if (abs(ddx) > 10 || abs(ddy) > 10) moved = true; p.x = ix + ddx.toInt(); p.y = iy + ddy.toInt(); wm.updateViewLayout(tv, p); true }
                MotionEvent.ACTION_UP -> {
                    if (isFps && !moved) {
                        val curMode = (prefs.getInt("hud_mode", 0) + 1) % 3
                        val cols = listOf("#00D2FF", "#22C55E", "#F59E0B", "#FFFFFF")
                        val nextCol = if (curMode == 0) cols[(cols.indexOf(prefs.getString("hud_color", "#00D2FF")) + 1) % cols.size] else (prefs.getString("hud_color", "#00D2FF") ?: "#00D2FF")
                        prefs.edit().putInt("hud_mode", curMode).putString("hud_color", nextCol).apply()
                        tv.setTextColor(Color.parseColor(nextCol)); tv.background = GradientDrawable().apply { setColor(Color.parseColor("#D90F172A")); setStroke(2, Color.parseColor(nextCol)); cornerRadius = 20f }
                    }; true
                }
                else -> true
            }
        }
        if (isFps) { fpsView = tv; fpsFrames = 0; fpsLastNs = 0L; Choreographer.getInstance().postFrameCallback(fpsCallback) } else { timerSec = 0; timerView = tv }
        runCatching { safeAddView(tv, p) }; bringCursorToTop()
    }


    private var fpsFrames = 0
    private var fpsLastNs = 0L
    private val fpsCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (fpsView == null) return
            if (fpsLastNs == 0L) fpsLastNs = frameTimeNanos
            fpsFrames++
            val diff = frameTimeNanos - fpsLastNs
            if (diff >= 1_000_000_000L) {
                val fps = (fpsFrames * 1_000_000_000L / diff).toInt()
                val prefs = getSharedPreferences("nexus_settings", MODE_PRIVATE)
                val parts = mutableListOf<String>()
                if (prefs.getBoolean("fps_show_fps", true)) parts.add("$fps FPS")
                val batIntent = if (prefs.getBoolean("fps_show_temp", true) || prefs.getBoolean("fps_show_bat", false)) registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) else null
                if (prefs.getBoolean("fps_show_temp", true)) {
                    val tempC = (batIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 350) ?: 350) / 10f
                    parts.add("${tempC}°C")
                }
                if (prefs.getBoolean("fps_show_ram", true)) {
                    val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
                    val freeMb = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }.availMem / (1024 * 1024)
                    parts.add("${freeMb}MB")
                }
                if (prefs.getBoolean("fps_show_bat", false)) {
                    val lvl = batIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
                    val scl = batIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
                    if (lvl >= 0 && scl > 0) parts.add("🔋${lvl * 100 / scl}%")
                }
                if (prefs.getBoolean("fps_show_clock", false)) {
                    parts.add(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()))
                }
                if (prefs.getBoolean("fps_show_engine", false)) parts.add("0ms")
                if (prefs.getBoolean("fps_show_key", false) && lastPressedKeyLabel.isNotBlank()) parts.add("[$lastPressedKeyLabel]")
                fpsView?.text = " " + (if (parts.isEmpty()) "$fps FPS" else parts.joinToString(" • ")) + " "
                applyFpsStyle()
                fpsFrames = 0; fpsLastNs = frameTimeNanos
            }
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    private fun runRamBoost(silent: Boolean = false) {
        if (ramBoosting) return
        ramBoosting = true
        macroExec.execute {
            try {
                val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
                val before = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }.availMem
                am.runningAppProcesses?.forEach { proc ->
                    proc.pkgList?.forEach { pkg ->
                        if (pkg != packageName && pkg != gamePkg && !pkg.startsWith("com.android.") && !pkg.startsWith("com.samsung.")) {
                            runCatching { am.killBackgroundProcesses(pkg) }
                        }
                    }
                }
                Runtime.getRuntime().gc()
                Thread.sleep(350L)
                val after = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }.availMem
                val diffMb = ((after - before) / (1024 * 1024)).coerceAtLeast(0L)
                if (!silent) {
                    handler.post {
                        runCatching {
                            val msg = if (diffMb > 0) "🚀 RAM BOOSTED • +${diffMb} MB FREED" else "🚀 RAM OPTIMIZED • SYSTEM CLEAN"
                            val banner = TextView(this).apply {
                                text = msg; setTextColor(Color.WHITE); textSize = 13f; setPadding(36, 22, 36, 22)
                                background = GradientDrawable().apply { setColor(Color.parseColor("#E60F172A")); setStroke(3, Color.parseColor("#22C55E")); cornerRadius = 32f }
                                alpha = 0f; scaleX = 0.8f; scaleY = 0.8f
                            }
                            val bp = WindowManager.LayoutParams(
                                WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE, PixelFormat.TRANSLUCENT
                            ).apply { gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL; y = 90 }
                            safeAddView(banner, bp)
                            banner.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(250).withEndAction {
                                handler.postDelayed({
                                    banner.animate().alpha(0f).setDuration(300).withEndAction { runCatching { wm.removeView(banner) } }.start()
                                }, 1400L)
                            }.start()
                        }
                    }
                }
            } finally {
                ramBoosting = false
            }
        }
    }

    override fun onDestroy() { super.onDestroy(); handler.removeCallbacks(watchRunnable); handler.removeCallbacks(joyLoop); stopAimLoop(); runCatching { Choreographer.getInstance().removeFrameCallback(fpsCallback) }; InputInjector.onTouchVisual = null; hideAllOverlays() }
}
