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
    private const val PROTO = "PONG_V4"
    @Volatile private var grabBinPath = ""
    @Volatile private var activeGrabProc: Process? = null
    private val pointers = LinkedHashMap<Int, FloatArray>()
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
        val id = p[1].toIntOrNull() ?: return
        when (p[0]) {
            "D" -> if (p.size >= 4) handleDown(id, p[2].toFloat(), p[3].toFloat())
            "M" -> if (p.size >= 4) handleMove(id, p[2].toFloat(), p[3].toFloat())
            "U" -> handleUp(id)
            "S" -> targetDisplayId = id
            "R" -> if (p.size >= 6) handleRecenter(id, p[2].toFloat(), p[3].toFloat(), p[4].toFloat(), p[5].toFloat())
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

    @Synchronized
    private fun handleDown(id: Int, x: Float, y: Float) {
        if (pointers.containsKey(id)) { handleMove(id, x, y); return }
        val wasEmpty = pointers.isEmpty()
        pointers[id] = floatArrayOf(x, y)
        val now = SystemClock.uptimeMillis()
        if (wasEmpty) downTime = now
        val idx = pointers.keys.indexOf(id)
        val action = if (wasEmpty) MotionEvent.ACTION_DOWN else MotionEvent.ACTION_POINTER_DOWN or (idx shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
        dispatch(action, now)
    }

    @Synchronized
    private fun handleMove(id: Int, x: Float, y: Float) {
        val pt = pointers[id] ?: return
        pt[0] = x; pt[1] = y
        dispatch(MotionEvent.ACTION_MOVE, SystemClock.uptimeMillis())
    }

    @Synchronized
    private fun handleRecenter(id: Int, cx: Float, cy: Float, nx: Float, ny: Float) {
        if (pointers.containsKey(id)) {
            handleUp(id)
            SystemClock.sleep(2)
        }
        handleDown(id, cx, cy)
        SystemClock.sleep(2)
        handleMove(id, nx, ny)
    }

    @Synchronized
    private fun handleUp(id: Int) {
        val idx = pointers.keys.indexOf(id)
        if (idx < 0) return
        val now = SystemClock.uptimeMillis()
        val action = if (pointers.size == 1) MotionEvent.ACTION_UP else MotionEvent.ACTION_POINTER_UP or (idx shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
        dispatch(action, now)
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
}
