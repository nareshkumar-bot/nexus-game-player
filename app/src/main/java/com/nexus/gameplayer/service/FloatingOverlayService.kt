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
        for (id in 3..15) {
            if (id !in used) { keyPointerMap[key] = id; return id }
        }
        return 3 + (abs(key.hashCode()) % 13)
    }

    private fun releasePid(key: String): Int = keyPointerMap.remove(key) ?: (3 + (abs(key.hashCode()) % 13))

    private val activeKeyTouches = ConcurrentHashMap<String, MutableList<Triple<String, Int, Pair<Float, Float>>>>()
    @Volatile private var cachedSmoothSens = 50
    @Volatile private var cachedHsKey = "Empty"
    @Volatile private var cachedHsSpeed = 180
    @Volatile private var cachedHsLimit = 160
    @Volatile private var cachedRecoilKey = "Empty"
    @Volatile private var cachedRecoilVal = 0
    @Volatile private var hsActive = false
    private var hsDraggedPx = 0f
    @Volatile private var cachedRecoilX = 0
    @Volatile private var cachedRecoilSpeed = 250
    @Volatile private var cachedRecoilLimit = 0
    @Volatile private var recoilActive = false
    private var recoilDraggedPx = 0f

    private val cursorLockObj = Any()
    private var cursorTargetX = 500f
    private var cursorTargetY = 300f
    @Volatile private var cursorDrawSize = 54f
    @Volatile private var cursorLoopRunning = false
    private var lastCursorFrameNs = 0L
    private var lastRealMouseMs = 0L
    private var idleDriftStartMs = 0L
    private var idleDriftX = 0f
    private var idleDriftY = 0f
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
                hsActive = false
                recoilActive = false
                return
            }
            val dtSec = if (lastFrameNs == 0L) 0.0083f else ((frameTimeNanos - lastFrameNs) / 1_000_000_000f).coerceIn(0.002f, 0.025f)
            lastFrameNs = frameTimeNanos

            val vNode = ActiveGameState.cachedNodes.firstOrNull { it.kind == "VIEW" }
            if (vNode != null) {
                var doIdleLift = false
                var liftX = 0f; var liftY = 0f
                var doDown = false
                var downX = 0f; var downY = 0f
                var sendMove = false
                var sendX = 0f; var sendY = 0f

                synchronized(aimLockObj) {
                    val nowMs = System.currentTimeMillis()
                    val rdx = rawAccX; val rdy = rawAccY
                    rawAccX = 0f; rawAccY = 0f
                    val hasMove = (rdx != 0f || rdy != 0f)
                    if (hasMove) lastAimInputMs = nowMs

                    val cx = vNode.x + 67f; val cy = vNode.y + 67f
                    val hasRecoil = recoilActive && cachedRecoilSpeed > 0 && (cachedRecoilVal != 0 || cachedRecoilX != 0)

                    // Clean Idle Lift: After 95ms stillness (and NOT firing/dragging), lift finger 1 cleanly.
                    // Never resets mid-drag or mid-fire (zero Fire/WASD stick), AND wipes Free Fire's touch-acceleration latch!
                    if (!hasMove && !hasRecoil && !isFiring) {
                        if (viewDown && (nowMs - lastAimInputMs) >= 95L) {
                            liftX = viewCurX; liftY = viewCurY
                            viewDown = false
                            viewCurX = cx; viewCurY = cy
                            targetViewX = cx; targetViewY = cy
                            lastSentViewFx = Float.NaN; lastSentViewFy = Float.NaN
                            doIdleLift = true
                        }
                    } else {
                        if (!viewDown) {
                            viewCurX = cx; viewCurY = cy
                            targetViewX = cx; targetViewY = cy
                            lastSentViewFx = cx; lastSentViewFy = cy
                            viewDown = true
                            lastAimInputMs = nowMs
                            doDown = true; downX = cx; downY = cy
                        }

                        // 1. Real-Time Calibrated 0-1000 1:1 Linear Mouse (same scale at every speed)
                        if (hasMove) {
                            val scaleX = (vNode.sensX.coerceIn(0, 1000) / 100f) * 0.55f * cachedDpiScale
                            val scaleY = (vNode.sensY.coerceIn(0, 1000) / 100f) * 0.55f * cachedDpiScale
                            targetViewX += rdx * scaleX
                            targetViewY += rdy * scaleY
                        }

                        // 2. Unified Recoil & Auto Drag Engine (Up/Down -100..+100, Left/Right -100..+100, Speed 0-1500, Limit 0-1500)
                        if (hasRecoil) {
                            val baseSpd = cachedRecoilSpeed * 6.5f * cachedDpiScale
                            var stepX = (cachedRecoilX / 100f) * baseSpd * dtSec
                            var stepY = -(cachedRecoilVal / 100f) * baseSpd * dtSec
                            val stepMag = kotlin.math.hypot(stepX.toDouble(), stepY.toDouble()).toFloat()
                            if (cachedRecoilLimit > 0 && stepMag > 0.01f) {
                                val limitPx = cachedRecoilLimit * 3.5f * cachedDpiScale
                                val rem = limitPx - recoilDraggedPx
                                if (rem <= 0.2f) {
                                    stepX = 0f; stepY = 0f
                                } else if (stepMag > rem) {
                                    val frac = rem / stepMag
                                    stepX *= frac; stepY *= frac
                                }
                            }
                            val appliedMag = kotlin.math.hypot(stepX.toDouble(), stepY.toDouble()).toFloat()
                            if (appliedMag > 0.01f) {
                                viewCurX += stepX; targetViewX += stepX
                                viewCurY += stepY; targetViewY += stepY
                                recoilDraggedPx += appliedMag
                            }
                        }

                        // 3. Smooth Interpolation + Anti-Acceleration Velocity Cap (100% distance preserved, blocks game accel latch!)
                        val smoothLvl = cachedSmoothSens.coerceIn(0, 200)
                        val remX = targetViewX - viewCurX
                        val remY = targetViewY - viewCurY
                        val remDist = kotlin.math.hypot(remX.toDouble(), remY.toDouble()).toFloat()
                        if (remDist > 0.02f) {
                            var moveX: Float
                            var moveY: Float
                            if (smoothLvl == 0 || remDist < 0.15f) {
                                moveX = remX; moveY = remY
                            } else {
                                val cutoff = (195f - smoothLvl * 0.60f).coerceIn(70f, 195f)
                                val blend = (1.0 - kotlin.math.exp((-dtSec * cutoff).toDouble())).toFloat().coerceIn(0.40f, 0.98f)
                                moveX = remX * blend
                                moveY = remY * blend
                            }
                            // Velocity guard: keeps per-event speed below Free Fire's acceleration trigger while carrying over 100% of remaining pixels!
                            val stepDist = kotlin.math.hypot(moveX.toDouble(), moveY.toDouble()).toFloat()
                            val maxFrameStep = (42f * cachedDpiScale) * (dtSec / 0.0083f).coerceIn(0.6f, 2.2f)
                            if (stepDist > maxFrameStep) {
                                val k = maxFrameStep / stepDist
                                moveX *= k; moveY *= k
                            }
                            viewCurX += moveX
                            viewCurY += moveY
                        }

                        if (lastSentViewFx.isNaN() || lastSentViewFy.isNaN() ||
                            abs(viewCurX - lastSentViewFx) >= 0.10f || abs(viewCurY - lastSentViewFy) >= 0.10f
                        ) {
                            lastSentViewFx = viewCurX; lastSentViewFy = viewCurY
                            sendMove = true; sendX = viewCurX; sendY = viewCurY
                        }
                    }
                }

                if (doIdleLift) {
                    InputInjector.up(1, liftX, liftY)
                } else {
                    if (doDown) InputInjector.down(1, downX, downY)
                    if (sendMove) InputInjector.move(1, sendX, sendY)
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
        cachedSmoothSens = OverlayPrefs.getSmoothSens(this)
        cachedHsKey = OverlayPrefs.getHsKey(this)
        cachedHsSpeed = OverlayPrefs.getHsSpeed(this)
        cachedHsLimit = OverlayPrefs.getHsLimit(this)
        cachedRecoilKey = OverlayPrefs.getRecoilKey(this)
        cachedRecoilVal = OverlayPrefs.getRecoilStrength(this)
        cachedRecoilX = OverlayPrefs.getRecoilX(this)
        cachedRecoilSpeed = OverlayPrefs.getRecoilSpeed(this)
        cachedRecoilLimit = OverlayPrefs.getRecoilLimit(this)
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
        if (!displayListenerRegistered) {
            (getSystemService(Context.DISPLAY_SERVICE) as DisplayManager).registerDisplayListener(displayListener, handler)
            displayListenerRegistered = true
        }
        InputInjector.attachAdb(this) { ok -> if (ok) handler.post { com.nexus.gameplayer.adb.AdbState.isActivated = true } }
        startForegroundNotif("Nexus Engine Running • Auto-detect active")
        val reqPkg = intent?.getStringExtra("GAME_PKG")
        val reqName = intent?.getStringExtra("GAME_NAME")
        if (!reqPkg.isNullOrBlank() && !reqName.isNullOrBlank()) { activateForGame(reqName, reqPkg); if (intent.getBooleanExtra("SHOW_LAUNCH_ANIM", false)) showLaunchAnimation(reqName) }
        handler.removeCallbacks(watchRunnable); handler.postDelayed(watchRunnable, 1000L)
        handler.removeCallbacks(joyLoop); handler.removeCallbacks(perfCleanerRunnable); handler.postDelayed(joyLoop, 130L)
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
    private var overlayCtx: Context? = null
    private var displayListenerRegistered = false

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = onDisplayTopologyChanged()
        override fun onDisplayRemoved(displayId: Int) = onDisplayTopologyChanged()
        override fun onDisplayChanged(displayId: Int) {}
    }

    private fun onDisplayTopologyChanged() {
        handler.post {
            val wasVisible = isOverlayVisible
            val pkg = gamePkg; val name = gameName
            if (wasVisible) hideAllOverlays(killRemote = true)
            refreshDisplayWindowManager()
            if (wasVisible && pkg.isNotBlank() && name.isNotBlank()) {
                activateForGame(name, pkg)
            }
        }
    }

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
                overlayCtx = uiCtx
                uiCtx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            } else {
                overlayCtx = this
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

    private val cursorFrameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!cursorLoopRunning || isViewLocked || cursorView == null) {
                cursorLoopRunning = false
                return
            }
            val dtSec = if (lastCursorFrameNs == 0L) 0.0083f else ((frameTimeNanos - lastCursorFrameNs) / 1_000_000_000f).coerceIn(0.002f, 0.025f)
            lastCursorFrameNs = frameTimeNanos

            val tx: Float; val ty: Float
            synchronized(cursorLockObj) { tx = cursorTargetX; ty = cursorTargetY }
            val dx = tx - cursorX
            val dy = ty - cursorY
            val dist = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat()

            if (dist > 0.15f) {
                val smoothLvl = cachedSmoothSens.coerceIn(0, 200)
                if (smoothLvl == 0 || dist < 0.4f) {
                    cursorX = tx; cursorY = ty
                } else {
                    val cutoff = 40f + (200 - smoothLvl) * 0.30f + (dist * 1.8f).coerceAtMost(120f)
                    val blend = (1.0 - kotlin.math.exp((-dtSec * cutoff).toDouble())).toFloat().coerceIn(0.35f, 0.95f)
                    cursorX += dx * blend
                    cursorY += dy * blend
                }
                cursorView?.invalidate()
                if (heldKeys.contains("Mouse-L")) {
                    InputInjector.move(2, cursorX, cursorY)
                }
                Choreographer.getInstance().postFrameCallback(this)
            } else {
                cursorX = tx; cursorY = ty
                cursorView?.invalidate()
                if (heldKeys.contains("Mouse-L")) {
                    InputInjector.move(2, cursorX, cursorY)
                }
                cursorLoopRunning = false
            }
        }
    }

    private fun kickCursorLoop() {
        if (cursorLoopRunning) return
        cursorLoopRunning = true
        lastCursorFrameNs = 0L
        handler.post { Choreographer.getInstance().postFrameCallback(cursorFrameCallback) }
    }

    private fun showNexusCursor() {
        if (cursorView != null) return
        val b = screenBounds()
        cursorX = b.width() / 2f; cursorY = b.height() / 2f
        synchronized(cursorLockObj) { cursorTargetX = cursorX; cursorTargetY = cursorY }
        cursorDrawSize = (getSharedPreferences("nexus_settings", MODE_PRIVATE).getInt("cursor_size", 24) * 2.2f).coerceIn(36f, 96f)

        val cv = object : View(overlayCtx ?: this) {
            private val outerStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#FF04101C")
                style = Paint.Style.STROKE
                strokeWidth = 6.5f
                strokeJoin = Paint.Join.ROUND
                strokeCap = Paint.Cap.ROUND
            }
            private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#FF00E5FF")
                style = Paint.Style.FILL
                alpha = 255
            }
            private val innerRim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                style = Paint.Style.STROKE
                strokeWidth = 2.4f
                strokeJoin = Paint.Join.ROUND
            }
            private val path = Path().apply {
                moveTo(3f, 3f); lineTo(3f, 45f); lineTo(15f, 34f)
                lineTo(25f, 49f); lineTo(32f, 45f); lineTo(22f, 30f); lineTo(38f, 30f); close()
            }
            override fun onDraw(c: Canvas) {
                val fire = OverlayPrefs.isFireMode(this@FloatingOverlayService)
                val st = cachedCursorStyle
                fill.color = when (st) {
                    1 -> Color.parseColor("#FF18E6B3")
                    2 -> Color.parseColor("#FFFF3B30")
                    3 -> Color.WHITE
                    else -> if (fire) Color.parseColor("#FFFF7A1A") else Color.parseColor("#FF00E5FF")
                }
                fill.alpha = 255
                outerStroke.alpha = 255
                innerRim.alpha = 255
                val sc = cursorDrawSize / 52f
                c.save()
                c.translate(cursorX, cursorY)
                c.scale(sc, sc)
                c.drawPath(path, outerStroke)
                c.drawPath(path, fill)
                c.drawPath(path, innerRim)
                c.restore()
            }
        }.apply {
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
            alpha = 1f
        }

        val p = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0; y = 0
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                fitInsetsTypes = 0; fitInsetsSides = 0
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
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
        handler.postDelayed({ applyGameSessionModes(pkg) }, 250L)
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
                if (isDown && SensitivityPanel.onSensKey != null) {
                    handler.post { SensitivityPanel.onSensKey?.invoke(key) }
                    return@startInputListener
                }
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
            onMouseMove = { rawDx, rawDy ->
                val nowMs = System.currentTimeMillis()
                // Idle Anti-Drift Gate: 0 deadzone while moving, blocks phantom 1-3px sleep/recalibration drift every 1-2 mins!
                var dx = rawDx.toFloat()
                var dy = rawDy.toFloat()
                if (nowMs - lastRealMouseMs > 420L) {
                    if (nowMs - idleDriftStartMs > 120L) {
                        idleDriftStartMs = nowMs; idleDriftX = 0f; idleDriftY = 0f
                    }
                    idleDriftX += dx; idleDriftY += dy
                    if (kotlin.math.hypot(idleDriftX.toDouble(), idleDriftY.toDouble()) < 4.0) {
                        return@startInputListener
                    }
                    dx = idleDriftX; dy = idleDriftY
                    idleDriftX = 0f; idleDriftY = 0f
                }
                lastRealMouseMs = nowMs

                val b = screenBounds()
                if (!isViewLocked) {
                    if (abs(dx) > 1200f || abs(dy) > 1200f) return@startInputListener
                    if (nowMs - lastRightClickMs < 25L) return@startInputListener
                    val smoothBoost = 0.65f + (cachedSmoothSens.coerceIn(0, 200) / 100f) * 1.15f
                    val dexSafeY = if (activeDisplayId != Display.DEFAULT_DISPLAY) 64f else 0f
                    synchronized(cursorLockObj) {
                        cursorTargetX = (cursorTargetX + dx * smoothBoost).coerceIn(0f, b.width().toFloat())
                        cursorTargetY = (cursorTargetY + dy * smoothBoost).coerceIn(0f, (b.height() - dexSafeY).coerceAtLeast(100f))
                    }
                    kickCursorLoop()
                } else {
                    if (abs(dx) > 2000f || abs(dy) > 2000f) return@startInputListener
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
            loadCachedSettings()
            ensureViewFingerDown()
            targetViewX = viewCurX; targetViewY = viewCurY
            lastSentViewFx = viewCurX; lastSentViewFy = viewCurY
            startAimLoop()
        } else {
            isFiring = false; hsActive = false; recoilActive = false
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
                synchronized(cursorLockObj) { cursorTargetX = cursorX; cursorTargetY = cursorY }
                cursorView?.invalidate()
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

        // Unified Recoil & Auto Drag Trigger: ONLY when View Lock is ON — 0ms instant step + continuous smooth drag!
        if (isViewLocked && cachedRecoilKey != "Empty" && keysMatch(cachedRecoilKey, keyName) &&
            cachedRecoilSpeed > 0 && (cachedRecoilVal != 0 || cachedRecoilX != 0) && viewNode != null
        ) {
            ensureViewFingerDown()
            var immX = 0f; var immY = 0f; var doImm = false
            synchronized(aimLockObj) {
                recoilDraggedPx = 0f
                recoilActive = true
                lastAimInputMs = System.currentTimeMillis()
                var fx = (cachedRecoilX / 100f) * cachedRecoilSpeed * 0.055f * cachedDpiScale
                var fy = -(cachedRecoilVal / 100f) * cachedRecoilSpeed * 0.055f * cachedDpiScale
                val fMag = kotlin.math.hypot(fx.toDouble(), fy.toDouble()).toFloat()
                if (cachedRecoilLimit > 0 && fMag > 0.01f) {
                    val limitPx = cachedRecoilLimit * 3.5f * cachedDpiScale
                    if (fMag > limitPx) {
                        val frac = limitPx / fMag
                        fx *= frac; fy *= frac
                    }
                }
                val applied = kotlin.math.hypot(fx.toDouble(), fy.toDouble()).toFloat()
                if (applied > 0.01f && viewDown) {
                    viewCurX += fx; targetViewX += fx
                    viewCurY += fy; targetViewY += fy
                    recoilDraggedPx += applied
                    lastSentViewFx = viewCurX; lastSentViewFy = viewCurY
                    immX = viewCurX; immY = viewCurY; doImm = true
                }
            }
            if (doImm) InputInjector.move(1, immX, immY)
            startAimLoop()
        }

        if (!isViewLocked) {
                    if (abs(dx) > 1200f || abs(dy) > 1200f) return@startInputListener
                    if (nowMs - lastRightClickMs < 25L) return@startInputListener
                    val smoothBoost = 0.65f + (cachedSmoothSens.coerceIn(0, 200) / 100f) * 1.15f
                    val dexSafeY = if (activeDisplayId != Display.DEFAULT_DISPLAY) 64f else 0f
                    synchronized(cursorLockObj) {
                        cursorTargetX = (cursorTargetX + dx * smoothBoost).coerceIn(0f, b.width().toFloat())
                        cursorTargetY = (cursorTargetY + dy * smoothBoost).coerceIn(0f, (b.height() - dexSafeY).coerceAtLeast(100f))
                    }
                    kickCursorLoop()
                } else {
                    if (abs(dx) > 2000f || abs(dy) > 2000f) return@startInputListener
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
            loadCachedSettings()
            ensureViewFingerDown()
            targetViewX = viewCurX; targetViewY = viewCurY
            lastSentViewFx = viewCurX; lastSentViewFy = viewCurY
            startAimLoop()
        } else {
            isFiring = false; hsActive = false; recoilActive = false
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
                synchronized(cursorLockObj) { cursorTargetX = cursorX; cursorTargetY = cursorY }
                cursorView?.invalidate()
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

        // Auto Headshot Trigger: ONLY active when View Lock is ON — 0ms INSTANT drag on EVERY press + smooth long press!
        if (isViewLocked && cachedHsKey != "Empty" && keysMatch(cachedHsKey, keyName) && cachedHsSpeed > 0 && viewNode != null) {
            ensureViewFingerDown()
            var immX = 0f; var immY = 0f; var doImm = false
            synchronized(aimLockObj) {
                hsDraggedPx = 0f
                hsActive = true
                var firstStep = (cachedHsSpeed * 0.055f * cachedDpiScale).coerceAtLeast(2.5f)
                if (cachedHsLimit > 0) {
                    val limitPx = cachedHsLimit * 3.5f * cachedDpiScale
                    firstStep = firstStep.coerceAtMost(limitPx)
                }
                if (firstStep > 0f && viewDown) {
                    viewCurY -= firstStep
                    targetViewY -= firstStep
                    hsDraggedPx += firstStep
                    lastSentViewFy = viewCurY
                    immX = viewCurX; immY = viewCurY; doImm = true
                }
            }
            if (doImm) InputInjector.move(1, immX, immY)
            startAimLoop()
        }

        // Recoil Trigger: ONLY active when View Lock is ON
        if (isViewLocked && cachedRecoilKey != "Empty" && keysMatch(cachedRecoilKey, keyName) && cachedRecoilVal != 0 && viewNode != null) {
            recoilActive = true
            ensureViewFingerDown()
            startAimLoop()
        }

        if (!isViewLocked) {
            if (keyName == "Mouse-R") { lastRightClickMs = System.currentTimeMillis(); return }
            if (keyName == "Mouse-L") { InputInjector.down(2, cursorX, cursorY); return }
        }

        // Support multiple MACRO nodes on same key
        val macros = nodes.withIndex().filter { (_, n) -> n.kind == "MACRO" && keysMatch(n.label, keyName) }
        macros.forEach { (idx, macro) ->
            macroExec.execute {
                runCatching {
                    val mKey = "MACRO_${macro.label}_$idx"
                    val mpid = allocPid(mKey)
                    repeat(macro.macroRepeat) {
                        if (macro.macroTermKey != "Empty" && heldKeys.any { keysMatch(macro.macroTermKey, it) }) return@execute
                        InputInjector.injectTap(macro.x + 67f, macro.y + 67f, mpid)
                        Thread.sleep(macro.macroDelayMs.toLong().coerceAtLeast(15L))
                    }
                    releasePid(mKey)
                }
            }
        }

        // Multi-button support: fire ALL buttons bound to the same key (e.g. 2-5 buttons on Z) simultaneously!
        val matched = nodes.withIndex().filter { (_, n) ->
            n.kind != "JOYSTICK" && n.kind != "VIEW" && n.kind != "MACRO" && keysMatch(n.label, keyName)
        }
        if (matched.isEmpty()) return

        val pressedList = activeKeyTouches.computeIfAbsent(keyName) { java.util.Collections.synchronizedList(mutableListOf()) }
        var didResetView = false; var didResetJoy = false; var didSwitchMouse = false

        matched.forEach { (idx, m) ->
            val cx = m.x + 67f; val cy = m.y + 67f
            val slotKey = "${keyName}#$idx"
            val pid = allocPid(slotKey)

            if (m.resetView && !didResetView) { didResetView = true; resetViewFinger() }
            if (m.resetJoy && !didResetJoy) { didResetJoy = true; resetJoystickFinger() }
            if (m.switchMouse && !didSwitchMouse) { didSwitchMouse = true; toggleMouseLock() }

            if (isViewLocked && keyName == "Mouse-L" && m.touchMode == "Press") {
                isFiring = true
                if (!viewDown) ensureViewFingerDown()
                pressedList.add(Triple(slotKey, pid, cx to cy))
                InputInjector.down(pid, cx, cy)
                return@forEach
            }

            val dur = m.tapDuration.toLong().coerceIn(0L, 500L)
            val interval = m.tapInterval.toLong().coerceIn(10L, 500L)
            when {
                m.kind == "SWIPE" -> InputInjector.injectSwipe(cx, cy, m.endX + 36f, m.endY + 36f, m.swipeSpeed, pid)
                m.touchMode == "Tap" -> macroExec.execute {
                    runCatching {
                        if (dur > 0L) Thread.sleep(dur)
                        InputInjector.down(pid, cx, cy); Thread.sleep(28L); InputInjector.up(pid, cx, cy)
                        releasePid(slotKey)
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
                        releasePid(slotKey)
                    }
                }
                m.touchMode == "Hold" -> {
                    val existing = toggledHoldKeys.remove(slotKey)
                    if (existing != null) {
                        InputInjector.up(existing.first, existing.second.first, existing.second.second)
                        releasePid(slotKey)
                    } else {
                        toggledHoldKeys[slotKey] = pid to (cx to cy)
                        InputInjector.down(pid, cx, cy)
                    }
                }
                else -> {
                    pressedList.add(Triple(slotKey, pid, cx to cy))
                    InputInjector.down(pid, cx, cy)
                }
            }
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
        if (cachedRecoilKey != "Empty" && keysMatch(cachedRecoilKey, keyName)) { recoilActive = false }
        if (!isViewLocked) {
            if (keyName == "Mouse-R") { lastRightClickMs = System.currentTimeMillis(); return }
            if (keyName == "Mouse-L") { InputInjector.up(2, cursorX, cursorY); return }
        }
        activeKeyTouches.remove(keyName)?.forEach { (slotKey, pid, pos) ->
            InputInjector.up(pid, pos.first, pos.second)
            releasePid(slotKey)
        }
        if (keyName == "Mouse-L") { isFiring = false }
        val matched = ActiveGameState.cachedNodes.withIndex().filter { (_, n) ->
            n.kind != "JOYSTICK" && n.kind != "VIEW" && n.kind != "MACRO" && keysMatch(n.label, keyName)
        }
        matched.forEach { (idx, m) ->
            if (m.touchMode == "Down/Up Tap" || m.touchMode == "Up Trigger") {
                val cx = m.x + 67f; val cy = m.y + 67f
                val slotKey = "${keyName}#up#$idx"
                val pid = allocPid(slotKey)
                val dur = m.tapDuration.toLong().coerceIn(20L, 400L)
                macroExec.execute { runCatching { InputInjector.down(pid, cx, cy); Thread.sleep(dur); InputInjector.up(pid, cx, cy); releasePid(slotKey) } }
            }
        }
    }

    private fun hideAllOverlays(killRemote: Boolean = true) {
        cleanupGameSessionModes()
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
        val visualBar = object : View(this) {
            private val prefs = getSharedPreferences("nexus_settings", MODE_PRIVATE)
            private val ovPrefListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
                loadCachedSettings()
            }
            private val prefListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
                if (key == "fire_mode") {
                    handler.post {
                        applyEdgeStyle()
                        cursorView?.invalidate()
                    }
                }
            }
            fun applyEdgeStyle() {
                val fire = OverlayPrefs.isFireMode(this@FloatingOverlayService)
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    if (fire) intArrayOf(Color.parseColor("#E65C1B06"), Color.parseColor("#F0290902"))
                    else intArrayOf(Color.parseColor("#CC0A2842"), Color.parseColor("#E606192B"))
                ).apply {
                    setStroke(4, Color.parseColor(if (fire) "#FF8C2B" else "#20E3FF"))
                    cornerRadius = 24f
                }
            }
            init { applyEdgeStyle() }
            override fun onAttachedToWindow() {
                super.onAttachedToWindow()
                applyEdgeStyle()
                prefs.registerOnSharedPreferenceChangeListener(prefListener)
                getSharedPreferences("nexus_overlay_prefs", MODE_PRIVATE).registerOnSharedPreferenceChangeListener(ovPrefListener)
            }
            override fun onDetachedFromWindow() {
                prefs.unregisterOnSharedPreferenceChangeListener(prefListener)
                getSharedPreferences("nexus_overlay_prefs", MODE_PRIVATE).unregisterOnSharedPreferenceChangeListener(ovPrefListener)
                super.onDetachedFromWindow()
            }
        }
        val barGravity = when (edge) {
            "RIGHT" -> Gravity.END or Gravity.CENTER_VERTICAL
            "TOP" -> Gravity.TOP or Gravity.CENTER_HORIZONTAL
            "BOTTOM" -> Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            else -> Gravity.START or Gravity.CENTER_VERTICAL
        }
        wrap.addView(visualBar, FrameLayout.LayoutParams(if (isHoriz) 136 else 22, if (isHoriz) 22 else 136, barGravity))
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
            "Sensitivity" -> openSensitivityPanel()
            "Game Timer" -> openSensitivityPanel()
            "Keymap Slots" -> openKeymapSlots()
            "Settings" -> openBasicSettings()
            "Touch Lock" -> showTouchLock()
            "RAM Boost" -> runRamBoost(silent = false)
            "DND Mode" -> toggleGameDnd()
            "MODE:Battery Saver" -> setPowerMode("Battery Saver")
            "MODE:Balanced" -> setPowerMode("Balanced")
            "MODE:Performance" -> setPowerMode("Performance")
            "Exit Overlay" -> hideAllOverlays()
            else -> Toast.makeText(this, "$action Enabled", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openSensitivityPanel() {
        popupView?.let { runCatching { wm.removeView(it) } }
        val panel = SensitivityPanel.build(this, onUpdated = { loadCachedSettings() }) {
            popupView?.let { runCatching { wm.removeView(it) } }; popupView = null
        }
        popupView = panel
        val p = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply { softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE }
        safeAddView(panel, p); bringCursorToTop()
    }

    private fun openRecoilPopup() {
        popupView?.let { runCatching { wm.removeView(it) } }
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(28, 24, 28, 24); background = GradientDrawable().apply { setColor(Color.parseColor("#EB08253A")); setStroke(3, Color.parseColor("#B320E3FF")); cornerRadius = 32f } }
        val cur = OverlayPrefs.getRecoil(this)
        val lbl = TextView(this).apply { text = "RECOIL CONTROL: $cur"; setTextColor(Color.WHITE); textSize = 14f }
        val sb = SeekBar(this).apply { max = 100; progress = cur; setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener { override fun onProgressChanged(s: SeekBar?, v: Int, f: Boolean) { lbl.text = "RECOIL CONTROL: $v"; OverlayPrefs.setRecoil(this@FloatingOverlayService, v) }; override fun onStartTrackingTouch(s: SeekBar?) {}; override fun onStopTrackingTouch(s: SeekBar?) {} }) }
        val done = TextView(this).apply { text = "DONE"; gravity = Gravity.CENTER; setTextColor(Color.WHITE); setPadding(0, 16, 0, 16); background = GradientDrawable().apply { setColor(Color.parseColor("#1A78FF")); cornerRadius = 20f }; setOnClickListener { popupView?.let { runCatching { wm.removeView(it) } }; popupView = null } }
        box.addView(lbl); box.addView(sb); box.addView(done); popupView = box
        safeAddView(box, WindowManager.LayoutParams(620, WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL, PixelFormat.TRANSLUCENT).apply { gravity = Gravity.CENTER })
    }

    private fun showTouchLock() {
        if (lockView != null) return
        val isFire = OverlayPrefs.isFireMode(this)
        val dimPct = OverlayPrefs.getLockDim(this)
        val lockFps = OverlayPrefs.getLockFps(this)

        // Apply real game FPS reduction immediately while Touch Lock is active
        if (lockFps > 0 && gamePkg.isNotBlank()) {
            InputInjector.setGamePerf(gamePkg, lockFps, "battery")
        }

        val root = FrameLayout(this)
        fun bgAlpha(dim: Int): Int = ((100 - dim).coerceIn(25, 96) * 2.45f).toInt().coerceIn(90, 240)
        root.setBackgroundColor(Color.argb(bgAlpha(dimPct), 0, 0, 0))

        val infoTv = TextView(this).apply {
            text = "🔒 TOUCH LOCKED\nBrightness: ${dimPct}%  •  FPS Limit: ${if (lockFps > 0) "${lockFps} FPS" else "OFF"}\n\n(Double Tap anywhere to Unlock)"
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#CCFFFFFF"))
            textSize = 14f
        }
        root.addView(infoTv, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER))

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
            PixelFormat.TRANSLUCENT
        ).apply {
            screenBrightness = (dimPct / 100f).coerceIn(0.01f, 0.80f)
        }

        val cfgBtn = TextView(this).apply {
            text = "⚙ Lock Settings"
            setTextColor(Color.WHITE); textSize = 12f; setTypeface(null, Typeface.BOLD)
            setPadding(28, 14, 28, 14)
            background = GradientDrawable().apply {
                setColor(Color.parseColor(if (isFire) "#CC5C1B06" else "#CC0D3856"))
                setStroke(2, Color.parseColor(if (isFire) "#FF8C2B" else "#20E3FF"))
                cornerRadius = 30f
            }
        }

        // Inline Live Settings Card inside Touch Lock
        val settingsCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 24, 32, 24)
            visibility = View.GONE
            background = GradientDrawable().apply {
                setColor(Color.parseColor(if (isFire) "#F2331004" else "#F2071E30"))
                setStroke(3, Color.parseColor(if (isFire) "#FF8C2B" else "#20E3FF"))
                cornerRadius = 36f
            }
        }
        settingsCard.addView(TextView(this).apply {
            text = "TOUCH LOCK BATTERY SETTINGS"; setTextColor(Color.parseColor(if (isFire) "#FF8C2B" else "#20E3FF"))
            textSize = 13.5f; setTypeface(null, Typeface.BOLD); setPadding(0, 0, 0, 12)
        })
        val dimLbl = TextView(this).apply { text = "Auto-Dim Brightness: ${dimPct}%"; setTextColor(Color.WHITE); textSize = 12.5f }
        settingsCard.addView(dimLbl)
        settingsCard.addView(SeekBar(this).apply {
            max = 59
            progress = (dimPct - 1).coerceIn(0, 59)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, f: Boolean) {
                    val v = p + 1
                    OverlayPrefs.setLockDim(this@FloatingOverlayService, v)
                    dimLbl.text = "Auto-Dim Brightness: ${v}%"
                    lp.screenBrightness = (v / 100f).coerceIn(0.01f, 0.80f)
                    root.setBackgroundColor(Color.argb(bgAlpha(v), 0, 0, 0))
                    val curFps = OverlayPrefs.getLockFps(this@FloatingOverlayService)
                    infoTv.text = "🔒 TOUCH LOCKED\nBrightness: ${v}%  •  FPS Limit: ${if (curFps > 0) "${curFps} FPS" else "OFF"}\n\n(Double Tap anywhere to Unlock)"
                    runCatching { wm.updateViewLayout(root, lp) }
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        })
        settingsCard.addView(TextView(this).apply { text = "Real Game FPS Limit"; setTextColor(Color.WHITE); textSize = 12.5f; setPadding(0, 12, 0, 6) })
        val fpsRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val fpsBtns = mutableListOf<Pair<TextView, Int>>()
        fun styleFps(sel: Int) {
            fpsBtns.forEach { (b, v) ->
                b.background = GradientDrawable().apply {
                    setColor(Color.parseColor(if (v == sel) (if (isFire) "#FF4D00" else "#1A78FF") else "#44334155"))
                    cornerRadius = 18f
                }
            }
        }
        listOf("OFF" to 0, "15 FPS" to 15, "20 FPS" to 20, "30 FPS" to 30).forEach { (t, v) ->
            val b = TextView(this).apply {
                text = t; setTextColor(Color.WHITE); textSize = 11f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER; setPadding(8, 12, 8, 12)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(4, 0, 4, 0) }
                setOnClickListener {
                    OverlayPrefs.setLockFps(this@FloatingOverlayService, v)
                    styleFps(v)
                    if (gamePkg.isNotBlank()) {
                        if (v > 0) InputInjector.setGamePerf(gamePkg, v, "battery")
                        else applyPowerMode(gamePkg)
                    }
                    val curDim = OverlayPrefs.getLockDim(this@FloatingOverlayService)
                    infoTv.text = "🔒 TOUCH LOCKED\nBrightness: ${curDim}%  •  FPS Limit: ${if (v > 0) "${v} FPS" else "OFF"}\n\n(Double Tap anywhere to Unlock)"
                }
            }
            fpsBtns.add(b to v); fpsRow.addView(b)
        }
        styleFps(lockFps)
        settingsCard.addView(fpsRow)
        settingsCard.addView(TextView(this).apply {
            text = "HIDE SETTINGS"; setTextColor(Color.WHITE); textSize = 12f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            setPadding(0, 14, 0, 14)
            background = GradientDrawable().apply { setColor(Color.parseColor(if (isFire) "#FF4D00" else "#1A78FF")); cornerRadius = 20f }
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = 14 }
            setOnClickListener { settingsCard.visibility = View.GONE }
        })

        cfgBtn.setOnClickListener {
            settingsCard.visibility = if (settingsCard.visibility == View.VISIBLE) View.GONE else View.VISIBLE
        }
        root.addView(cfgBtn, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = 64 })
        root.addView(settingsCard, FrameLayout.LayoutParams(660, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER))

        var lastTap = 0L
        root.setOnClickListener {
            if (settingsCard.visibility == View.VISIBLE) return@setOnClickListener
            val now = System.currentTimeMillis()
            if (now - lastTap < 400L) {
                runCatching { wm.removeView(lockView) }
                lockView = null
                applyPowerMode(gamePkg)
                Toast.makeText(this, "Touch Unlocked • Brightness & FPS Restored", Toast.LENGTH_SHORT).show()
            }
            lastTap = now
        }
        lockView = root
        safeAddView(root, lp)
    }

    private fun openCrosshairPicker() {
        popupView?.let { runCatching { wm.removeView(it) } }
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(28, 24, 28, 24); background = GradientDrawable().apply { setColor(Color.parseColor("#EB08253A")); setStroke(3, Color.parseColor("#B320E3FF")); cornerRadius = 36f } }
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
                val icon = runCatching { packageManager.getApplicationIcon(gamePkg) }.getOrNull()
                val animView = WaterLaunchAnimationView(this, name, icon, OverlayPrefs.isFireMode(this)).apply {
                    alpha = 0f
                    scaleX = 0.92f
                    scaleY = 0.92f
                }
                val lp = WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT
                ).apply {
                    gravity = Gravity.TOP or Gravity.START
                    x = 0; y = 0
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                        fitInsetsTypes = 0
                        fitInsetsSides = 0
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    }
                }
                safeAddView(animView, lp)
                animView.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(320L).start()
                handler.postDelayed({
                    animView.animate()
                        .alpha(0f)
                        .scaleX(1.08f)
                        .scaleY(1.08f)
                        .setDuration(420L)
                        .withEndAction { runCatching { wm.removeView(animView) } }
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
            private val gloss = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(190, 255, 255, 255) }
            private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.4f; color = Color.parseColor("#D9D8FAFF") }
            override fun onDraw(canvas: Canvas) {
                nodes.forEach { n ->
                    val r = if (n.kind == "JOYSTICK") n.radius / 2f else 38f
                    val cx = n.x + r + 25f; val cy = n.y + r + 25f
                    val fireHud = OverlayPrefs.isFireMode(this@FloatingOverlayService)
                    rim.color = Color.parseColor(if (fireHud) "#D9FFD17A" else "#D9D8FAFF")
                    fill.shader = RadialGradient(
                        cx - r * 0.25f, cy - r * 0.25f, r * 1.1f,
                        if (fireHud) intArrayOf(Color.parseColor("#33FFE08A"), Color.parseColor("#66FF7A1A"), Color.parseColor("#A6D93800"))
                        else intArrayOf(Color.parseColor("#24FFFFFF"), Color.parseColor("#555CE0FF"), Color.parseColor("#9E20C8FF")),
                        floatArrayOf(0f, 0.65f, 1f),
                        Shader.TileMode.CLAMP
                    )
                    canvas.drawCircle(cx, cy, r, fill)
                    canvas.drawCircle(cx, cy, r, rim)
                    canvas.drawCircle(cx - r * 0.38f, cy - r * 0.38f, (r * 0.13f).coerceIn(3f, 8f), gloss)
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
        cursorDrawSize = sz.toFloat()
        cursorView?.invalidate()
        refreshKeymapHud()
        if (isOverlayVisible) applyPowerMode(gamePkg)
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

    private var batteryDimView: View? = null
    private var dndActiveSession = false

    private val perfCleanerRunnable = object : Runnable {
        override fun run() {
            if (isOverlayVisible && OverlayPrefs.getPerfMode(this@FloatingOverlayService) == "Performance") {
                runRamBoost(silent = true)
                handler.postDelayed(this, 10_000L)
            }
        }
    }

    private fun applyGameSessionModes(pkg: String) {
        if (pkg.isBlank()) return
        if (OverlayPrefs.isDndEnabled(this)) {
            applyDndState(true)
        }
        applyPowerMode(pkg)
    }

    private fun cleanupGameSessionModes() {
        handler.removeCallbacks(perfCleanerRunnable)
        removeBatteryDimOverlay()
        if (dndActiveSession) applyDndState(false)
        if (gamePkg.isNotBlank()) InputInjector.setGamePerf(gamePkg, 0, "standard")
    }

    private fun toggleGameDnd() {
        val next = !OverlayPrefs.isDndEnabled(this)
        OverlayPrefs.setDndEnabled(this, next)
        applyDndState(next)
        Toast.makeText(
            this,
            if (next) "🔕 Game-Only DND ON (Notifications muted in game)" else "🔔 Game DND OFF",
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun applyDndState(enable: Boolean) {
        dndActiveSession = enable
        InputInjector.setDnd(enable)
        runCatching {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.isNotificationPolicyAccessGranted) {
                nm.setInterruptionFilter(
                    if (enable) NotificationManager.INTERRUPTION_FILTER_ALARMS
                    else NotificationManager.INTERRUPTION_FILTER_ALL
                )
            }
        }
    }

    private fun setPowerMode(mode: String) {
        OverlayPrefs.setPerfMode(this, mode)
        applyPowerMode(gamePkg)
        val msg = when (mode) {
            "Performance" -> "⚡ Performance Mode ON (10s Auto RAM Clean + Max FPS)"
            "Battery Saver" -> "🔋 Battery Saver ON (${OverlayPrefs.getBatteryFps(this)} FPS + Dim)"
            else -> "⚖ Balanced Mode ON"
        }
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    private fun applyPowerMode(pkg: String) {
        handler.removeCallbacks(perfCleanerRunnable)
        val mode = OverlayPrefs.getPerfMode(this)
        when (mode) {
            "Performance" -> {
                removeBatteryDimOverlay()
                if (pkg.isNotBlank()) InputInjector.setGamePerf(pkg, 0, "performance")
                runRamBoost(silent = true)
                handler.postDelayed(perfCleanerRunnable, 10_000L)
            }
            "Battery Saver" -> {
                val capFps = OverlayPrefs.getBatteryFps(this)
                if (pkg.isNotBlank()) InputInjector.setGamePerf(pkg, capFps, "battery")
                updateBatteryDimOverlay(OverlayPrefs.getBatteryDim(this))
                runRamBoost(silent = true)
            }
            else -> {
                removeBatteryDimOverlay()
                if (pkg.isNotBlank()) InputInjector.setGamePerf(pkg, 0, "standard")
            }
        }
    }

    private fun updateBatteryDimOverlay(dimPct: Int) {
        handler.post {
            if (dimPct <= 0 || !isOverlayVisible) {
                removeBatteryDimOverlay()
                return@post
            }
            val alpha = (dimPct * 1.9f).toInt().coerceIn(0, 145)
            val bright = ((100 - dimPct) / 100f).coerceIn(0.15f, 0.85f)
            val lp = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
            ).apply { screenBrightness = bright }
            val existing = batteryDimView
            if (existing != null) {
                existing.setBackgroundColor(Color.argb(alpha, 0, 0, 0))
                runCatching { wm.updateViewLayout(existing, lp) }
            } else {
                val v = View(this).apply { setBackgroundColor(Color.argb(alpha, 0, 0, 0)) }
                batteryDimView = v
                safeAddView(v, lp)
                bringCursorToTop()
            }
        }
    }

    private fun removeBatteryDimOverlay() {
        handler.post {
            batteryDimView?.let { runCatching { wm.removeView(it) } }
            batteryDimView = null
        }
    }

    private fun runRamBoost(silent: Boolean = false) {
        if (ramBoosting) return
        ramBoosting = true
        macroExec.execute {
            try {
                val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
                val before = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }.availMem

                // 1. Real ADB/Root Shell Force-Stop + Recents Clear (except Nexus & active Game!)
                InputInjector.cleanRam(packageName, gamePkg)

                // 2. Local fallback kill for non-protected background processes
                am.runningAppProcesses?.forEach { proc ->
                    proc.pkgList?.forEach { pkg ->
                        if (pkg != packageName && pkg != gamePkg && !pkg.startsWith("com.android.") && !pkg.startsWith("com.samsung.")) {
                            runCatching { am.killBackgroundProcesses(pkg) }
                        }
                    }
                }
                Runtime.getRuntime().gc()
                Thread.sleep(550L)
                val after = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }.availMem
                val diffMb = ((after - before) / (1024 * 1024)).coerceAtLeast(0L)
                if (!silent) {
                    handler.post {
                        runCatching {
                            val isFire = OverlayPrefs.isFireMode(this)
                            val msg = if (diffMb > 0) " 🚀 RAM BOOSTED • +${diffMb} MB FREED & RECENTS CLEANED" else " 🚀 BACKGROUND & RECENTS APPS CLOSED"
                            val banner = TextView(this).apply {
                                text = msg; setTextColor(Color.WHITE); textSize = 12.5f; setTypeface(null, Typeface.BOLD); setPadding(36, 20, 36, 20)
                                background = GradientDrawable().apply {
                                    setColor(Color.parseColor(if (isFire) "#EB331004" else "#EB08253A"))
                                    setStroke(3, Color.parseColor(if (isFire) "#FF8C2B" else "#18E6B3"))
                                    cornerRadius = 32f
                                }
                                alpha = 0f; scaleX = 0.85f; scaleY = 0.85f
                            }
                            val bp = WindowManager.LayoutParams(
                                WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                                PixelFormat.TRANSLUCENT
                            ).apply { gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL; y = 90 }
                            safeAddView(banner, bp)
                            banner.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(220).withEndAction {
                                handler.postDelayed({
                                    banner.animate().alpha(0f).setDuration(280).withEndAction { runCatching { wm.removeView(banner) } }.start()
                                }, 1500L)
                            }.start()
                        }
                    }
                }
            } finally {
                ramBoosting = false
            }
        }
    }

    override fun onDestroy() { super.onDestroy(); if (displayListenerRegistered) { runCatching { (getSystemService(Context.DISPLAY_SERVICE) as DisplayManager).unregisterDisplayListener(displayListener) }; displayListenerRegistered = false }; handler.removeCallbacks(watchRunnable); handler.removeCallbacks(joyLoop); stopAimLoop(); runCatching { Choreographer.getInstance().removeFrameCallback(fpsCallback) }; InputInjector.onTouchVisual = null; hideAllOverlays() }
}
