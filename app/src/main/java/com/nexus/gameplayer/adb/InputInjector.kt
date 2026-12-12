package com.nexus.gameplayer.adb

import android.content.Context
import java.util.Locale
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.Executors

object InputInjector {
    private val exec = Executors.newSingleThreadExecutor()
    private var appCtx: Context? = null
    private var adbManager: NexusAdbManager? = null
    private var touchSocket: Socket? = null
    private var touchOut: OutputStream? = null
    @Volatile var daemonReady = false
    @Volatile var onTouchVisual: ((action: Int, id: Int, x: Float, y: Float) -> Unit)? = null

    fun attachAdb(ctx: Context, onReady: ((Boolean) -> Unit)? = null) {
        appCtx = ctx.applicationContext
        adbManager = NexusAdbManager.getInstance(ctx)
        startTouchServer(onReady)
    }

    private fun connectDaemonSocket(): Boolean {
        return runCatching {
            val s = Socket()
            s.connect(InetSocketAddress("127.0.0.1", 27183), 250)
            s.tcpNoDelay = true
            s.soTimeout = 350
            val out = s.getOutputStream()
            out.write("PING\n".toByteArray()); out.flush()
            val pong = BufferedReader(InputStreamReader(s.getInputStream())).readLine()
            if (pong != "PONG") { s.close(); return false }
            s.soTimeout = 0
            runCatching { touchSocket?.close() }
            touchSocket = s
            touchOut = out
            daemonReady = true
            true
        }.getOrDefault(false)
    }

    fun startTouchServer(onReady: ((Boolean) -> Unit)? = null) {
        exec.execute {
            if (touchSocket != null && !touchSocket!!.isClosed && touchOut != null) {
                daemonReady = true; onReady?.invoke(true); return@execute
            }
            if (connectDaemonSocket()) { onReady?.invoke(true); return@execute }
            val mgr = adbManager
            val ctx = appCtx
            if (mgr == null || ctx == null || !mgr.isConnected) {
                daemonReady = false; onReady?.invoke(false); return@execute
            }
            var ok = false
            runCatching {
                val apkPath = ctx.applicationInfo.sourceDir
                val binPath = "${ctx.applicationInfo.nativeLibraryDir}/libnexus_grab.so"
                val launchCmd = "cp $binPath /data/local/tmp/nexus_grab 2>/dev/null; chmod 755 /data/local/tmp/nexus_grab; " +
                    "pkill -f NexusTouchServer 2>/dev/null; sleep 0.1; " +
                    "if command -v setsid >/dev/null 2>&1; then " +
                    "CLASSPATH=$apkPath setsid app_process / com.nexus.gameplayer.server.NexusTouchServer --daemon </dev/null >/dev/null 2>&1 & " +
                    "else " +
                    "CLASSPATH=$apkPath nohup app_process / com.nexus.gameplayer.server.NexusTouchServer --daemon </dev/null >/dev/null 2>&1 & " +
                    "fi"
                mgr.execShell(launchCmd)
                for (attempt in 1..10) {
                    Thread.sleep(160L)
                    if (connectDaemonSocket()) { ok = true; break }
                }
            }
            daemonReady = ok
            onReady?.invoke(ok)
        }
    }

    fun probeDaemonAsync(cb: (Boolean) -> Unit) {
        exec.execute {
            val ok = if (touchSocket != null && !touchSocket!!.isClosed && touchOut != null) true else connectDaemonSocket()
            daemonReady = ok
            cb(ok)
        }
    }

    fun resetServerState() {
        daemonReady = false
        runCatching { touchSocket?.close() }
        touchSocket = null; touchOut = null
    }

    private fun send(line: String) {
        exec.execute {
            if (touchOut == null || touchSocket == null || touchSocket!!.isClosed) {
                if (!connectDaemonSocket()) return@execute
            }
            runCatching {
                touchOut?.apply { write("$line\n".toByteArray()); flush() }
            }.onFailure {
                runCatching { touchSocket?.close() }
                touchSocket = null; touchOut = null
                if (connectDaemonSocket()) {
                    runCatching { touchOut?.apply { write("$line\n".toByteArray()); flush() } }
                } else {
                    daemonReady = false
                }
            }
        }
    }

    private fun fmt(v: Float) = String.format(Locale.US, "%.2f", v)

    fun recenter(pointerId: Int, cx: Float, cy: Float, nx: Float, ny: Float) {
        onTouchVisual?.invoke(1, pointerId, nx, ny)
        send("R $pointerId ${fmt(cx)} ${fmt(cy)} ${fmt(nx)} ${fmt(ny)}")
    }

    fun down(pointerId: Int, x: Float, y: Float) {
        onTouchVisual?.invoke(0, pointerId, x, y)
        send("D $pointerId ${fmt(x)} ${fmt(y)}")
    }

    fun move(pointerId: Int, x: Float, y: Float) {
        onTouchVisual?.invoke(1, pointerId, x, y)
        send("M $pointerId ${fmt(x)} ${fmt(y)}")
    }

    fun up(pointerId: Int, x: Float = 0f, y: Float = 0f) {
        onTouchVisual?.invoke(2, pointerId, x, y)
        send("U $pointerId")
    }

    fun injectTap(x: Float, y: Float, pointerId: Int = 2) {
        onTouchVisual?.invoke(0, pointerId, x, y)
        send("T $pointerId ${x.toInt()} ${y.toInt()}")
        exec.execute { Thread.sleep(40); onTouchVisual?.invoke(2, pointerId, x, y) }
    }

    fun injectSwipe(x1: Float, y1: Float, x2: Float, y2: Float, duration: Int, pointerId: Int = 9) {
        exec.execute {
            if (touchOut == null || touchSocket == null || touchSocket!!.isClosed) {
                if (!connectDaemonSocket()) return@execute
            }
            val out = touchOut ?: return@execute
            runCatching {
                val steps = (duration / 12).coerceIn(3, 15)
                onTouchVisual?.invoke(0, pointerId, x1, y1)
                out.write("D $pointerId ${x1.toInt()} ${y1.toInt()}\n".toByteArray()); out.flush()
                for (s in 1..steps) {
                    val t = s.toFloat() / steps
                    val cx = x1 + (x2 - x1) * t; val cy = y1 + (y2 - y1) * t
                    onTouchVisual?.invoke(1, pointerId, cx, cy)
                    out.write("M $pointerId ${cx.toInt()} ${cy.toInt()}\n".toByteArray()); out.flush()
                    Thread.sleep(12)
                }
                out.write("U $pointerId\n".toByteArray()); out.flush()
                onTouchVisual?.invoke(2, pointerId, x2, y2)
            }
        }
    }
}
