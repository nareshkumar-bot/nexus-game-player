package com.nexus.gameplayer.server

import android.os.SystemClock
import android.view.InputDevice
import android.view.InputEvent
import android.view.MotionEvent
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.lang.reflect.Method
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.Executors

object NexusTouchServer {
    private const val PROTO = "PONG_V107"
    @Volatile private var grabBinPath = ""
    @Volatile private var activeGrabProc: Process? = null
    private val pointers = java.util.TreeMap<Int, FloatArray>()
    private var lastEventTime = 0L

    // === LEGEND DAEMON-NATIVE 120Hz AIM ENGINE (ZERO TCP ROUND-TRIP) ===
    private val daemonAimLock = Any()
    private val daemonWakeLock = java.util.concurrent.locks.ReentrantLock()
    private val daemonWakeCond = daemonWakeLock.newCondition()
    @Volatile private var daemonWakeSignaled = false
    @Volatile private var daemonPumpStarted = false
    @Volatile private var aimLocked = false
    @Volatile private var daemonFiring = false
    @Volatile private var daemonViewDown = false
    @Volatile private var daemonViewPid = 14
    @Volatile private var daemonSyncedFromFire = false
    @Volatile private var aimOriginX = 1600f
    @Volatile private var aimOriginY = 540f
    @Volatile private var aimScaleX = 0.55f
    @Volatile private var aimScaleY = 0.55f
    @Volatile private var aimSmooth = 0
    @Volatile private var aimPollHz = 0
    private var daemonNeedFarJump = false
    private var daemonFarJumpNs = 0L
    @Volatile private var aimOobScale = 0.25f
    @Volatile private var aimScrW = 2400f
    @Volatile private var aimScrH = 1080f
    private var daemonAccDx = 0f
    private var daemonAccDy = 0f
    private var daemonRemX = 0f
    private var daemonRemY = 0f
    private var daemonCurX = 1600f
    private var daemonCurY = 540f
    private var daemonLastInputNs = 0L
    private var daemonLastTickNs = 0L
    private var daemonLastSendNs = 0L
    private var daemonNeedReset = false
    private var daemonPendingReDown = false
    private var daemonWrapReadyNs = 0L
    private var daemonRecoilActive = false
    private var daemonRecX = 0
    private var daemonRecY = 0
    private var daemonRecSpeed = 0
    private var daemonRecLimit = 0
    private var daemonRecDpi = 1f
    private var daemonRecDragged = 0f
    private var downTime = 0L
    private var imInstance: Any? = null
    private var injectMethod: Method? = null
    private var setDisplayIdMethod: Method? = null
    @Volatile private var targetDisplayId = 0
    private var daemonTag = ""
    private val pool = Executors.newCachedThreadPool()

    @JvmStatic
    fun main(args: Array<String>) {
        initInputManager()
        val dIdx = args.indexOf("--daemon")
        if (dIdx >= 0) {
            daemonTag = args.getOrNull(dIdx + 1) ?: ""
            grabBinPath = args.getOrNull(dIdx + 2) ?: ""
            runCatching { java.io.File("/data/local/tmp/nexus_daemon.pid").writeText("${android.os.Process.myPid()}\n") }
            startDaemonServers()
            return
        }
        val reader = BufferedReader(InputStreamReader(System.`in`))
        while (true) {
            val line = reader.readLine() ?: break
            processLine(line)
        }
    }

    private fun startDaemonServers() {
        startDaemonAimPump()
        pool.execute {
            runCatching {
                val ss = ServerSocket(27183, 8, InetAddress.getByName("127.0.0.1")).apply { reuseAddress = true }
                while (true) {
                    val sock = ss.accept()
                    pool.execute { handleTouchClient(sock) }
                }
            }
        }
        pool.execute {
            runCatching {
                val ss = ServerSocket(27184, 4, InetAddress.getByName("127.0.0.1")).apply { reuseAddress = true }
                while (true) {
                    val sock = ss.accept()
                    pool.execute { handleInputClient(sock) }
                }
            }
        }
        while (true) { SystemClock.sleep(60_000L) }
    }

    private fun handleTouchClient(sock: Socket) {
        runCatching {
            sock.tcpNoDelay = true
            val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
            val out = PrintWriter(sock.getOutputStream(), true)
            while (true) {
                val line = reader.readLine() ?: break
                when (line) {
                    "PING" -> out.println("$PROTO $daemonTag")
                    "QUIT" -> {
                        stopActiveGrab()
                        runCatching { java.io.File("/data/local/tmp/nexus_daemon.pid").delete() }
                        runCatching { sock.close() }
                        System.exit(0)
                    }
                    else -> processLine(line)
                }
            }
        }
        runCatching { sock.close() }
    }

    private fun stopActiveGrab() {
        val prev = activeGrabProc
        activeGrabProc = null
        if (prev != null) {
            runCatching { prev.destroy() }
            SystemClock.sleep(50)
            runCatching { if (prev.isAlive) prev.destroyForcibly() }
        }
        runCatching {
            val pf = java.io.File("/data/local/tmp/nexus_grab.pid")
            if (pf.exists()) {
                val pid = pf.readText().trim().toIntOrNull()
                if (pid != null && pid > 1) { android.os.Process.sendSignal(pid, 15); SystemClock.sleep(50) }
                pf.delete()
            }
        }
    }

    private fun pickGrabExecutable(): String? {
        val tmp = java.io.File("/data/local/tmp/nexus_grab")
        if (tmp.exists() && tmp.canExecute()) return tmp.absolutePath
        if (grabBinPath.isNotBlank()) {
            val apkBin = java.io.File(grabBinPath)
            if (apkBin.exists() && apkBin.canExecute()) return apkBin.absolutePath
        }
        return null
    }

    private fun handleInputClient(sock: Socket) {
        var proc: Process? = null
        runCatching {
            sock.tcpNoDelay = true
            val out = PrintWriter(sock.getOutputStream(), true)
            out.println("READY")
            stopActiveGrab()
            val grabExe = pickGrabExecutable()
            val startedAt = SystemClock.uptimeMillis()
            var receivedAny = false
            if (grabExe != null) {
                proc = runCatching { ProcessBuilder(grabExe).redirectErrorStream(false).start() }.getOrNull()
                activeGrabProc = proc
                if (proc != null) {
                    val reader = BufferedReader(InputStreamReader(proc!!.inputStream))
                    while (!sock.isClosed) {
                        val line = reader.readLine() ?: break
                        receivedAny = true
                        if (aimLocked && line.startsWith("R ")) {
                            onDaemonRawMouse(line)
                            continue
                        }
                        out.println(line)
                        if (out.checkError()) break
                    }
                }
            }
            if (!sock.isClosed && !out.checkError() && (!receivedAny || (SystemClock.uptimeMillis() - startedAt < 1000L))) {
                runCatching { proc?.destroyForcibly() }
                proc = ProcessBuilder("/system/bin/getevent", "-l").redirectErrorStream(false).start()
                activeGrabProc = proc
                val fbReader = BufferedReader(InputStreamReader(proc!!.inputStream))
                var fbAccX = 0; var fbAccY = 0
                while (!sock.isClosed) {
                    val line = fbReader.readLine() ?: break
                    if (aimLocked) {
                        val sp = line.trim().split(Regex("\\s+"))
                        if (sp.size >= 4 && sp[1] == "EV_REL") {
                            val v = sp[3].toLongOrNull(16)?.toInt() ?: 0
                            if (sp[2] == "REL_X") { fbAccX += v; continue }
                            if (sp[2] == "REL_Y") { fbAccY += v; continue }
                        } else if (sp.size >= 2 && sp[1] == "EV_SYN") {
                            if (fbAccX != 0 || fbAccY != 0) {
                                onDaemonRawDelta(fbAccX, fbAccY)
                                fbAccX = 0; fbAccY = 0
                            }
                            continue
                        }
                    }
                    out.println(line)
                    if (out.checkError()) break
                }
            }
        }
        runCatching { proc?.destroy() }
        SystemClock.sleep(40)
        runCatching { if (proc?.isAlive == true) proc?.destroyForcibly() }
        if (activeGrabProc === proc) activeGrabProc = null
        runCatching { sock.close() }
    }

    private fun processLine(line: String) {
        val p = line.trim().split(" ")
        if (p.size < 2) return
        when (p[0]) {
            "CLEAN" -> { if (p.size >= 3) handleCleanRam(p[1], p[2]); return }
            "DND" -> { handleDnd(p[1] == "1"); return }
            "FPS" -> { if (p.size >= 4) handleGameFps(p[1], p[2].toIntOrNull() ?: 0, p[3]); return }
            "AIM" -> { handleAimConfig(p); return }
            "REC" -> { handleRecoilConfig(p); return }
            "FSTATE" -> { daemonFiring = (p[1] == "1"); return }
            "ARESET" -> { handleResetAim(); return }
            "CLEARALL" -> { handleClearAll(); return }
            "RM" -> { if (p.size >= 3) onDaemonRawDelta(p[1].toIntOrNull() ?: 0, p[2].toIntOrNull() ?: 0); return }
        }
        val id = p[1].toIntOrNull() ?: return
        when (p[0]) {
            "D" -> if (p.size >= 4) handleDown(id, p[2].toFloat(), p[3].toFloat())
            "M" -> if (p.size >= 4) handleMove(id, p[2].toFloat(), p[3].toFloat())
            "U" -> handleUp(id)
            "S" -> targetDisplayId = id
            "R" -> if (p.size >= 6) handleRecenter(id, p[2].toFloat(), p[3].toFloat(), p[4].toFloat(), p[5].toFloat())
            "W" -> if (p.size >= 7) handleSwap(id, p[2].toIntOrNull() ?: return, p[3].toFloat(), p[4].toFloat(), p[5].toFloat(), p[6].toFloat())
            "T" -> if (p.size >= 4) {
                handleDown(id, p[2].toFloat(), p[3].toFloat())
                SystemClock.sleep(15)
                handleUp(id)
            }
        }
    }

    private fun initInputManager() {
        for (clsName in listOf("android.hardware.input.InputManagerGlobal", "android.hardware.input.InputManager")) {
            try {
                val cls = Class.forName(clsName)
                imInstance = cls.getMethod("getInstance").invoke(null)
                injectMethod = cls.getMethod("injectInputEvent", InputEvent::class.java, Int::class.javaPrimitiveType)
                setDisplayIdMethod = runCatching { InputEvent::class.java.getMethod("setDisplayId", Int::class.javaPrimitiveType) }.getOrNull()
                    ?: runCatching { InputEvent::class.java.getDeclaredMethod("setDisplayId", Int::class.javaPrimitiveType).apply { isAccessible = true } }.getOrNull()
                    ?: runCatching { MotionEvent::class.java.getMethod("setDisplayId", Int::class.javaPrimitiveType) }.getOrNull()
                return
            } catch (_: Throwable) {}
        }
    }

    private fun nextEventTime(): Long {
        val now = SystemClock.uptimeMillis()
        val t = if (now >= lastEventTime) now else lastEventTime
        lastEventTime = t
        return t
    }

    @Synchronized
    private fun handleDown(id: Int, x: Float, y: Float) {
        if (aimLocked && id in 3..12 && !daemonViewDown && !pointers.containsKey(daemonViewPid) && System.nanoTime() >= daemonWrapReadyNs) {
            val ox = aimOriginX; val oy = aimOriginY
            daemonViewDown = true
            daemonSyncedFromFire = true
            val wasEmptyV = pointers.isEmpty()
            pointers[daemonViewPid] = floatArrayOf(ox, oy)
            val tv = nextEventTime()
            if (wasEmptyV) downTime = tv
            val idxV = pointers.keys.indexOf(daemonViewPid)
            val actV = if (wasEmptyV) MotionEvent.ACTION_DOWN else MotionEvent.ACTION_POINTER_DOWN or (idxV shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
            dispatch(actV, tv)
        }
        if (pointers.containsKey(id)) { handleMove(id, x, y); return }
        val wasEmpty = pointers.isEmpty()
        pointers[id] = floatArrayOf(x, y)
        val t = nextEventTime()
        if (wasEmpty) downTime = t
        val idx = pointers.keys.indexOf(id)
        val action = if (wasEmpty) MotionEvent.ACTION_DOWN else MotionEvent.ACTION_POINTER_DOWN or (idx shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
        dispatch(action, t)
    }

    @Synchronized
    private fun handleMove(id: Int, x: Float, y: Float) {
        val pt = pointers[id] ?: return
        pt[0] = x; pt[1] = y
        dispatch(MotionEvent.ACTION_MOVE, nextEventTime())
    }

    @Synchronized
    private fun handleRecenter(id: Int, cx: Float, cy: Float, nx: Float, ny: Float) {
        if (pointers.containsKey(id)) {
            handleUp(id)
        }
        handleDown(id, cx, cy)
        if (nx != cx || ny != cy) {
            handleMove(id, nx, ny)
        }
    }

    @Synchronized
    private fun handleSwap(oldId: Int, newId: Int, cx: Float, cy: Float, nx: Float, ny: Float) {
        if (pointers.containsKey(oldId)) {
            handleUp(oldId)
        }
        handleDown(newId, cx, cy)
        if (nx != cx || ny != cy) {
            handleMove(newId, nx, ny)
        }
    }

    @Synchronized
    private fun handleUp(id: Int) {
        val idx = pointers.keys.indexOf(id)
        if (idx < 0) return
        val t = nextEventTime()
        val action = if (pointers.size == 1) MotionEvent.ACTION_UP else MotionEvent.ACTION_POINTER_UP or (idx shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
        dispatch(action, t)
        pointers.remove(id)
    }

    private fun dispatch(action: Int, eventTime: Long) {
        val count = pointers.size
        if (count == 0) return
        val props = arrayOfNulls<MotionEvent.PointerProperties>(count)
        val coords = arrayOfNulls<MotionEvent.PointerCoords>(count)
        var i = 0
        for ((id, xy) in pointers) {
            props[i] = MotionEvent.PointerProperties().apply { this.id = id; this.toolType = MotionEvent.TOOL_TYPE_FINGER }
            coords[i] = MotionEvent.PointerCoords().apply { this.x = xy[0]; this.y = xy[1]; this.pressure = 0.5f; this.size = 0.04f; this.touchMajor = 8f; this.touchMinor = 8f }
            i++
        }
        val ev = MotionEvent.obtain(downTime, eventTime, action, count, props, coords, 0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0)
        if (targetDisplayId != 0) runCatching { setDisplayIdMethod?.invoke(ev, targetDisplayId) }
        try { injectMethod?.invoke(imInstance, ev, 0) } catch (_: Throwable) {} finally { ev.recycle() }
    }


    private fun signalDaemonAim() {
        daemonWakeLock.lock()
        try { daemonWakeSignaled = true; daemonWakeCond.signal() }
        finally { daemonWakeLock.unlock() }
    }

    private fun onDaemonRawDelta(dx: Int, dy: Int) {
        if (kotlin.math.abs(dx) > 2000 || kotlin.math.abs(dy) > 2000) return
        val nowNs = System.nanoTime()
        if (nowNs - daemonLastInputNs > 1_500_000_000L && kotlin.math.abs(dx) <= 1 && kotlin.math.abs(dy) <= 1) return
        synchronized(daemonAimLock) {
            daemonAccDx += dx.toFloat()
            daemonAccDy += dy.toFloat()
            daemonLastInputNs = nowNs
        }
        signalDaemonAim()
    }

    private fun onDaemonRawMouse(line: String) {
        val sp = line.indexOf(' ', 2)
        if (sp <= 2) return
        val dx = line.substring(2, sp).toIntOrNull() ?: return
        val dy = line.substring(sp + 1).trim().toIntOrNull() ?: return
        onDaemonRawDelta(dx, dy)
    }

    private fun handleAimConfig(p: List<String>) {
        if (p.size < 9) return
        val locked = (p[1] == "1")
        val rawOx = p[2].toFloatOrNull() ?: 1450f
        val rawOy = p[3].toFloatOrNull() ?: 480f
        val sx = (p[4].toFloatOrNull() ?: 0.55f).coerceIn(0f, 30f)
        val sy = (p[5].toFloatOrNull() ?: 0.55f).coerceIn(0f, 30f)
        val sm = (p[6].toIntOrNull() ?: 0).coerceIn(0, 100)
        val w = (p[7].toFloatOrNull() ?: 2400f).coerceAtLeast(640f)
        val h = (p[8].toFloatOrNull() ?: 1080f).coerceAtLeast(360f)
        val rawHz = p.getOrNull(10)?.toIntOrNull() ?: 0
        val hz = if (rawHz == 125 || rawHz == 250 || rawHz == 500) rawHz else 0

        val ox = rawOx.coerceIn(w * 0.68f, w * 0.82f)
        val oy = rawOy.coerceIn(h * 0.26f, h * 0.48f)

        startDaemonAimPump()
        synchronized(daemonAimLock) {
            val wasLocked = aimLocked
            aimScrW = w; aimScrH = h; aimOriginX = ox; aimOriginY = oy
            aimScaleX = sx; aimScaleY = sy; aimSmooth = sm; aimPollHz = hz; aimLocked = locked
            if (!locked) {
                daemonAccDx = 0f; daemonAccDy = 0f; daemonRemX = 0f; daemonRemY = 0f
                daemonRecoilActive = false; daemonFiring = false
                daemonPendingReDown = false; daemonNeedReset = false; daemonNeedFarJump = false
            } else if (!wasLocked) {
                daemonAccDx = 0f; daemonAccDy = 0f; daemonRemX = 0f; daemonRemY = 0f
                daemonPendingReDown = false; daemonNeedReset = false
                daemonLastInputNs = System.nanoTime()
            }
        }
        signalDaemonAim()
    }

    @Synchronized
    private fun handleClearAll() {
        synchronized(daemonAimLock) {
            daemonAccDx = 0f; daemonAccDy = 0f; daemonRemX = 0f; daemonRemY = 0f
            daemonRecoilActive = false; daemonFiring = false
            daemonViewDown = false; daemonPendingReDown = false
            daemonNeedReset = false; daemonNeedFarJump = false
        }
        for (id in pointers.keys.toList()) handleUp(id)
    }

    private fun handleRecoilConfig(p: List<String>) {
        if (p.size < 7) return
        val active = (p[1] == "1")
        synchronized(daemonAimLock) {
            daemonRecoilActive = active
            if (active) {
                daemonRecX = p[2].toIntOrNull() ?: 0; daemonRecY = p[3].toIntOrNull() ?: 0
                daemonRecSpeed = p[4].toIntOrNull() ?: 0; daemonRecLimit = p[5].toIntOrNull() ?: 0
                daemonRecDpi = (p[6].toFloatOrNull() ?: 1f).coerceIn(0.5f, 2.5f)
                daemonRecDragged = 0f
                var fx = (daemonRecX / 100f) * daemonRecSpeed * 0.055f * daemonRecDpi
                var fy = -(daemonRecY / 100f) * daemonRecSpeed * 0.055f * daemonRecDpi
                val fMag = kotlin.math.hypot(fx.toDouble(), fy.toDouble()).toFloat()
                if (daemonRecLimit > 0 && fMag > 0.01f) {
                    val lim = daemonRecLimit * 3.5f * daemonRecDpi
                    if (fMag > lim) { val k = lim / fMag; fx *= k; fy *= k }
                }
                val app = kotlin.math.hypot(fx.toDouble(), fy.toDouble()).toFloat()
                if (app > 0.01f) { daemonRemX += fx; daemonRemY += fy; daemonRecDragged += app; daemonLastInputNs = System.nanoTime() }
            }
        }
        signalDaemonAim()
    }

    private fun handleResetAim() {
        synchronized(daemonAimLock) {
            daemonAccDx = 0f; daemonAccDy = 0f; daemonRemX = 0f; daemonRemY = 0f
            daemonNeedReset = true
        }
        signalDaemonAim()
    }

    private fun startDaemonAimPump() {
        if (daemonPumpStarted) return
        daemonPumpStarted = true
        Thread({
            runCatching { android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_URGENT_AUDIO) }
            while (true) {
                var act = 0 // 1=down, 2=move, 3=up, 4=0ms same-frame down+farX-jump (level Y!)
                var pidOut = daemonViewPid
                var ax = 0f; var ay = 0f; var bx = 0f; var by = 0f
                var waitNs = 16_000_000L
                val nowNs = System.nanoTime()
                val dtSec = if (daemonLastTickNs == 0L) 0.002f else ((nowNs - daemonLastTickNs) / 1_000_000_000f).coerceIn(0.0005f, 0.020f)
                daemonLastTickNs = nowNs

                synchronized(daemonAimLock) {
                    // Launch X far right (+12000px), keep Y strictly LEVEL at oy -> 0% vertical tilt on lock!
                    val farX = (aimScrW + 12000f).coerceAtMost(24000f)
                    val minFarX = aimScrW + 1000f
                    val ox = aimOriginX.coerceIn(aimScrW * 0.68f, aimScrW * 0.82f)
                    val oy = aimOriginY.coerceIn(aimScrH * 0.26f, aimScrH * 0.48f)

                    if (daemonSyncedFromFire) {
                        daemonSyncedFromFire = false
                        daemonCurX = farX; daemonCurY = oy
                        daemonAccDx = 0f; daemonAccDy = 0f; daemonRemX = 0f; daemonRemY = 0f
                        act = 2; pidOut = daemonViewPid; ax = farX; ay = oy
                        daemonLastSendNs = nowNs; waitNs = 1_500_000L
                    } else if (!aimLocked) {
                        if (daemonViewDown) { act = 3; pidOut = daemonViewPid; daemonViewDown = false }
                        daemonPendingReDown = false; daemonNeedReset = false; daemonNeedFarJump = false
                        waitNs = 50_000_000L
                    } else if (daemonPendingReDown) {
                        if (nowNs >= daemonWrapReadyNs) {
                            daemonPendingReDown = false; daemonNeedFarJump = false
                            daemonAccDx = 0f; daemonAccDy = 0f; daemonRemX = 0f; daemonRemY = 0f
                            daemonCurX = farX; daemonCurY = oy; daemonViewDown = true
                            act = 4; pidOut = daemonViewPid; ax = ox; ay = oy; bx = farX; by = oy
                            daemonLastSendNs = nowNs; waitNs = 1_500_000L
                        } else {
                            waitNs = (daemonWrapReadyNs - nowNs).coerceIn(300_000L, 2_500_000L)
                        }
                    } else if (daemonNeedReset && daemonViewDown) {
                        daemonNeedReset = false; daemonNeedFarJump = false
                        act = 3; pidOut = daemonViewPid; daemonViewDown = false
                        daemonViewPid = if (daemonViewPid == 14) 13 else 14
                        daemonPendingReDown = true; daemonWrapReadyNs = nowNs + 2_000_000L; waitNs = 2_000_000L
                    } else if (!daemonViewDown) {
                        daemonViewPid = if (daemonViewPid == 14) 13 else 14
                        daemonNeedFarJump = false
                        daemonAccDx = 0f; daemonAccDy = 0f; daemonRemX = 0f; daemonRemY = 0f
                        daemonCurX = farX; daemonCurY = oy; daemonViewDown = true
                        act = 4; pidOut = daemonViewPid; ax = ox; ay = oy; bx = farX; by = oy
                        daemonLastSendNs = nowNs; waitNs = 1_500_000L
                    } else {
                        val hasFreshInput = (daemonAccDx != 0f || daemonAccDy != 0f)
                        if (hasFreshInput) {
                            daemonRemX += daemonAccDx * aimScaleX
                            daemonRemY += daemonAccDy * aimScaleY
                            daemonAccDx = 0f; daemonAccDy = 0f
                        }

                        val hasRec = daemonRecoilActive && daemonRecSpeed > 0 && (daemonRecY != 0 || daemonRecX != 0)
                        if (hasRec) {
                            val baseSpd = daemonRecSpeed * 6.5f * daemonRecDpi
                            var rx = (daemonRecX / 100f) * baseSpd * dtSec
                            var ry = -(daemonRecY / 100f) * baseSpd * dtSec
                            val rMag = kotlin.math.hypot(rx.toDouble(), ry.toDouble()).toFloat()
                            if (daemonRecLimit > 0 && rMag > 0.01f) {
                                val lim = daemonRecLimit * 3.5f * daemonRecDpi
                                val rem = lim - daemonRecDragged
                                if (rem <= 0.2f) { rx = 0f; ry = 0f }
                                else if (rMag > rem) { val k = rem / rMag; rx *= k; ry *= k }
                            }
                            val app = kotlin.math.hypot(rx.toDouble(), ry.toDouble()).toFloat()
                            if (app > 0.01f) { daemonRemX += rx; daemonRemY += ry; daemonRecDragged += app; daemonLastInputNs = nowNs }
                        }

                        val pacingNs = when (aimPollHz) {
                            125 -> 8_000_000L
                            250 -> 4_000_000L
                            500 -> 2_000_000L
                            else -> 0L // No Limit
                        }

                        val remDist = kotlin.math.hypot(daemonRemX.toDouble(), daemonRemY.toDouble()).toFloat()
                        if (remDist >= 0.02f) {
                            val elapsedNs = if (daemonLastSendNs == 0L) 2_000_000L else (nowNs - daemonLastSendNs)
                            val ready = if (pacingNs == 0L) (hasFreshInput || elapsedNs >= 1_500_000L) else (elapsedNs >= pacingNs)
                            if (ready) {
                                val dtStepSec = (elapsedNs / 1_000_000_000f).coerceIn(0.001f, 0.020f)
                                val normX = if (aimScaleX > 0.0005f) daemonRemX / aimScaleX else 0f
                                val normY = if (aimScaleY > 0.0005f) daemonRemY / aimScaleY else 0f
                                val rawRem = kotlin.math.hypot(normX.toDouble(), normY.toDouble())

                                // Zero-Delay Adaptive Smoothness (1-Euro): silky on micro-aim, 0ms instant on fast flicks!
                                val take = if (aimSmooth == 0 || rawRem < 0.35) {
                                    1.0f
                                } else {
                                    val s = aimSmooth.coerceIn(0, 100) / 100.0
                                    val minCutoff = 130.0 * Math.pow(0.20, s) // 100 -> 26Hz silk (zero mud/delay)
                                    val rawSpeed = rawRem / dtStepSec.coerceAtLeast(0.002f)
                                    val cutoffHz = minCutoff + rawSpeed * (0.045 * (1.25 - 0.55 * s))
                                    (1.0 - Math.exp(-dtStepSec * cutoffHz)).toFloat().coerceIn(0.12f, 1.0f)
                                }

                                var stepX = daemonRemX * take
                                var stepY = daemonRemY * take

                                // Generous separate-axis safety cap (never chokes fast Y headshot drags!)
                                val dtMs = (elapsedNs / 1_000_000f).coerceIn(1f, 16f)
                                val maxStepX = 40f * dtMs
                                val maxStepY = 240f * dtMs
                                if (kotlin.math.abs(stepX) > maxStepX) stepX = if (stepX > 0f) maxStepX else -maxStepX
                                if (kotlin.math.abs(stepY) > maxStepY) stepY = if (stepY > 0f) maxStepY else -maxStepY

                                daemonRemX -= stepX; daemonRemY -= stepY
                                daemonCurX = (daemonCurX + stepX).coerceIn(minFarX, 32000f)
                                daemonCurY = (daemonCurY + stepY).coerceIn(-28000f, 28000f)
                                act = 2; pidOut = daemonViewPid; ax = daemonCurX; ay = daemonCurY
                                daemonLastSendNs = nowNs
                                val left = kotlin.math.hypot(daemonRemX.toDouble(), daemonRemY.toDouble())
                                val nextWait = if (pacingNs == 0L) 1_500_000L else pacingNs
                                waitNs = if (left >= 0.02 || hasRec) nextWait else 22_000_000L
                            } else {
                                val targetNs = if (pacingNs == 0L) 1_500_000L else pacingNs
                                waitNs = (targetNs - elapsedNs).coerceIn(200_000L, targetNs)
                            }
                        } else {
                            daemonRemX = 0f; daemonRemY = 0f
                            waitNs = if (hasRec) (if (pacingNs == 0L) 1_500_000L else pacingNs) else 28_000_000L
                        }
                    }
                }
                when (act) {
                    1 -> handleDown(pidOut, ax, ay)
                    2 -> handleMove(pidOut, ax, ay)
                    3 -> handleUp(pidOut)
                    4 -> { handleDown(pidOut, ax, ay); handleMove(pidOut, bx, by) }
                }
                daemonWakeLock.lock()
                try { if (!daemonWakeSignaled) daemonWakeCond.awaitNanos(waitNs); daemonWakeSignaled = false }
                catch (_: InterruptedException) {} finally { daemonWakeLock.unlock() }
            }
        }, "NexusDaemonAim").apply { isDaemon = true; start() }
    }

    private fun runSh(cmd: String): String = runCatching {
        val proc = ProcessBuilder("/system/bin/sh", "-c", cmd).redirectErrorStream(true).start()
        val out = BufferedReader(InputStreamReader(proc.inputStream)).readText()
        proc.waitFor()
        out
    }.getOrDefault("")

    private fun handleCleanRam(nexusPkg: String, gamePkg: String) {
        pool.execute {
            runCatching {
                val pkgs = runSh("pm list packages -3 2>/dev/null")
                    .lineSequence()
                    .map { it.removePrefix("package:").trim() }
                    .filter { pkg ->
                        pkg.isNotEmpty() &&
                            pkg != nexusPkg &&
                            pkg != gamePkg &&
                            !pkg.contains("launcher", true) &&
                            !pkg.contains("inputmethod", true) &&
                            !pkg.contains("keyboard", true) &&
                            !pkg.contains("honeyboard", true) &&
                            !pkg.contains("gboard", true) &&
                            !pkg.startsWith("com.android.")
                    }
                    .toList()

                val cmds = StringBuilder()
                pkgs.forEach { pkg -> cmds.append("am force-stop '").append(pkg).append("' 2>/dev/null; ") }

                val recents = runSh("dumpsys activity recents 2>/dev/null")
                val idRegex = Regex("""\bid=(\d+)""")
                var curId: String? = null
                var curSkip = false
                val toRemove = mutableListOf<String>()
                recents.lineSequence().forEach { ln ->
                    if (ln.contains("Recent #")) {
                        if (curId != null && !curSkip) toRemove.add(curId!!)
                        curId = idRegex.find(ln)?.groupValues?.getOrNull(1)
                        curSkip = ln.contains("home", true) || ln.contains("launcher", true) ||
                            ln.contains(nexusPkg) || (gamePkg.isNotEmpty() && ln.contains(gamePkg))
                    } else if (curId != null) {
                        if (ln.contains(nexusPkg) || (gamePkg.isNotEmpty() && ln.contains(gamePkg)) ||
                            ln.contains("launcher", true) || ln.contains("systemui", true) ||
                            ln.contains("type=home", true)) {
                            curSkip = true
                        }
                    }
                }
                if (curId != null && !curSkip) toRemove.add(curId!!)
                toRemove.distinct().forEach { tid ->
                    cmds.append("am task remove ").append(tid).append(" 2>/dev/null || cmd activity remove-task ").append(tid).append(" 2>/dev/null; ")
                }
                cmds.append("am kill-all 2>/dev/null; true")
                runSh(cmds.toString())
            }
        }
    }

    private fun handleDnd(enable: Boolean) {
        pool.execute {
            if (enable) {
                runSh("cmd notification set_dnd alarms 2>/dev/null || cmd notification set_dnd priority 2>/dev/null")
            } else {
                runSh("cmd notification set_dnd off 2>/dev/null")
            }
        }
    }

    private fun handleGameFps(gamePkg: String, fps: Int, mode: String) {
        if (gamePkg.isBlank() || gamePkg == "none") return
        pool.execute {
            val modeNum = when (mode) { "performance" -> 2; "battery" -> 3; else -> 1 }
            val scale = when {
                fps in 1..25 -> "0.7"
                mode == "battery" -> "0.8"
                else -> "1.0"
            }
            val cmd = if (fps > 0) {
                "cmd game mode $mode '$gamePkg' 2>/dev/null; " +
                    "cmd game set --mode $mode --fps $fps '$gamePkg' 2>/dev/null; " +
                    "cmd game set --fps $fps '$gamePkg' 2>/dev/null; " +
                    "device_config put game_overlay '$gamePkg' mode=$modeNum,fps=$fps,downscaleFactor=$scale 2>/dev/null; true"
            } else {
                "cmd game mode $mode '$gamePkg' 2>/dev/null; " +
                    "cmd game set --mode $mode --fps 0 '$gamePkg' 2>/dev/null; " +
                    "device_config delete game_overlay '$gamePkg' 2>/dev/null; true"
            }
            runSh(cmd)
        }
    }
}
