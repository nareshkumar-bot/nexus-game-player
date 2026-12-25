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
    private const val PROTO = "PONG_V7"
    @Volatile private var grabBinPath = ""
    @Volatile private var activeGrabProc: Process? = null
    private val pointers = java.util.TreeMap<Int, FloatArray>()
    private var lastEventTime = 0L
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
                while (!sock.isClosed) {
                    val line = fbReader.readLine() ?: break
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
        val t = if (now > lastEventTime) now else lastEventTime + 1L
        lastEventTime = t
        return t
    }

    @Synchronized
    private fun handleDown(id: Int, x: Float, y: Float) {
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
            coords[i] = MotionEvent.PointerCoords().apply { this.x = xy[0]; this.y = xy[1]; this.pressure = 1f; this.size = 1f }
            i++
        }
        val ev = MotionEvent.obtain(downTime, eventTime, action, count, props, coords, 0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0)
        if (targetDisplayId != 0) runCatching { setDisplayIdMethod?.invoke(ev, targetDisplayId) }
        try { injectMethod?.invoke(imInstance, ev, 0) } catch (_: Throwable) {} finally { ev.recycle() }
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
