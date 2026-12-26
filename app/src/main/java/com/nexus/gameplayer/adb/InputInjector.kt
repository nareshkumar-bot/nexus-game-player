package com.nexus.gameplayer.adb

import android.content.Context
import io.github.muntashirakon.adb.AdbStream
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.util.Locale
import java.util.concurrent.Executors

object InputInjector {
    private val exec = Executors.newSingleThreadExecutor()
    private var appCtx: Context? = null
    private var adbManager: NexusAdbManager? = null
    private var touchSocket: Socket? = null
    private var fallbackStream: AdbStream? = null
    private var touchOut: OutputStream? = null
    private var connectedApkTag = ""
    @Volatile var daemonReady = false
    @Volatile var onTouchVisual: ((action: Int, id: Int, x: Float, y: Float) -> Unit)? = null

    fun attachAdb(ctx: Context, onReady: ((Boolean) -> Unit)? = null) {
        appCtx = ctx.applicationContext
        adbManager = NexusAdbManager.getInstance(ctx)
        startTouchServer(onReady)
    }

    private fun expectedTag(): String = appCtx?.applicationInfo?.sourceDir ?: ""

    private fun connectDaemonSocket(): Boolean {
        val want = "PONG_V106 ${expectedTag()}".trim()
        return runCatching {
            val s = Socket()
            s.connect(InetSocketAddress("127.0.0.1", 27183), 250)
            s.tcpNoDelay = true
            s.soTimeout = 350
            val out = s.getOutputStream()
            out.write("PING\n".toByteArray()); out.flush()
            val pong = BufferedReader(InputStreamReader(s.getInputStream())).readLine()?.trim() ?: ""
            if (pong != want) {
                // Stale daemon from an older APK install -> tell it to exit cleanly!
                runCatching { out.write("QUIT\n".toByteArray()); out.flush() }
                s.close()
                return false
            }
            s.soTimeout = 0
            runCatching { touchSocket?.close() }
            runCatching { fallbackStream?.close() }; fallbackStream = null
            touchSocket = s
            touchOut = out
            connectedApkTag = expectedTag()
            daemonReady = true
            AdbState.isActivated = true
            true
        }.getOrDefault(false)
    }

    private fun startDirectAdbFallback(): Boolean {
        val mgr = adbManager ?: return false
        val ctx = appCtx ?: return false
        if (!mgr.isConnected) return false
        return runCatching {
            runCatching { fallbackStream?.close() }
            val stream = mgr.openStream("shell:")
            val out = stream.openOutputStream()
            val apkPath = ctx.applicationInfo.sourceDir
            out.write("export CLASSPATH=\"$apkPath\"; exec app_process / com.nexus.gameplayer.server.NexusTouchServer\n".toByteArray())
            out.flush()
            fallbackStream = stream
            touchOut = out
            connectedApkTag = apkPath
            daemonReady = false
            true
        }.getOrDefault(false)
    }

    fun startTouchServer(onReady: ((Boolean) -> Unit)? = null) {
        exec.execute {
            val tag = expectedTag()
            if (touchOut != null && connectedApkTag == tag &&
                ((touchSocket != null && !touchSocket!!.isClosed) || (fallbackStream != null && !fallbackStream!!.isClosed))) {
                onReady?.invoke(true); return@execute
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
                val launchCmd = "if [ -f /data/local/tmp/nexus_grab.pid ]; then kill -9 \$(cat /data/local/tmp/nexus_grab.pid) 2>/dev/null; rm -f /data/local/tmp/nexus_grab.pid; fi; " +
                    "if [ -f /data/local/tmp/nexus_daemon.pid ]; then kill -9 \$(cat /data/local/tmp/nexus_daemon.pid) 2>/dev/null; rm -f /data/local/tmp/nexus_daemon.pid; fi; " +
                    "cp -f \"$binPath\" /data/local/tmp/nexus_grab 2>/dev/null; chmod 755 /data/local/tmp/nexus_grab 2>/dev/null; " +
                    "sleep 0.12; export CLASSPATH=\"$apkPath\"; " +
                    "(setsid app_process / com.nexus.gameplayer.server.NexusTouchServer --daemon \"$apkPath\" \"$binPath\" </dev/null >/data/local/tmp/nexus_daemon.log 2>&1 &)"
                mgr.execShell(launchCmd)
                for (attempt in 1..12) {
                    Thread.sleep(160L)
                    if (connectDaemonSocket()) { ok = true; break }
                }
            }
            if (!ok) {
                // Universal fallback for OEMs/Android 17 builds that block background daemon sockets
                ok = startDirectAdbFallback()
            }
            onReady?.invoke(ok)
        }
    }

    fun probeDaemonAsync(cb: (Boolean) -> Unit) {
        exec.execute {
            val ok = (touchSocket != null && !touchSocket!!.isClosed && connectedApkTag == expectedTag()) || connectDaemonSocket()
            daemonReady = ok
            cb(ok)
        }
    }

    fun resetServerState() {
        daemonReady = false
        runCatching { touchSocket?.close() }; touchSocket = null
        runCatching { fallbackStream?.close() }; fallbackStream = null
        touchOut = null; connectedApkTag = ""
    }

    private fun ensureOutput(): OutputStream? {
        if (touchOut != null && ((touchSocket != null && !touchSocket!!.isClosed) || (fallbackStream != null && !fallbackStream!!.isClosed))) {
            return touchOut
        }
        if (connectDaemonSocket()) return touchOut
        if (startDirectAdbFallback()) return touchOut
        return null
    }

    private fun send(line: String) {
        exec.execute {
            val out = ensureOutput() ?: return@execute
            runCatching {
                out.write("$line\n".toByteArray())
                out.flush()
            }.onFailure {
                runCatching { touchSocket?.close() }; touchSocket = null
                runCatching { fallbackStream?.close() }; fallbackStream = null
                touchOut = null
                ensureOutput()?.let { retryOut ->
                    runCatching { retryOut.write("$line\n".toByteArray()); retryOut.flush() }
                }
            }
        }
    }

    private fun fmt(v: Float) = String.format(Locale.US, "%.2f", v)

    fun recenter(pointerId: Int, cx: Float, cy: Float, nx: Float, ny: Float) {
        onTouchVisual?.invoke(1, pointerId, nx, ny)
        send("R $pointerId ${fmt(cx)} ${fmt(cy)} ${fmt(nx)} ${fmt(ny)}")
    }

    fun swapView(oldId: Int, newId: Int, cx: Float, cy: Float, nx: Float, ny: Float) {
        onTouchVisual?.invoke(2, oldId, 0f, 0f)
        onTouchVisual?.invoke(0, newId, cx, cy)
        if (nx != cx || ny != cy) onTouchVisual?.invoke(1, newId, nx, ny)
        send("W $oldId $newId ${fmt(cx)} ${fmt(cy)} ${fmt(nx)} ${fmt(ny)}")
    }

    fun setDisplayId(displayId: Int) = send("S $displayId")

    fun configAim(locked: Boolean, ox: Float, oy: Float, sx: Float, sy: Float, smooth: Int, w: Float, h: Float, oobScale: Float = 1.0f, pollHz: Int = 0) =
        send("AIM ${if (locked) 1 else 0} ${fmt(ox)} ${fmt(oy)} ${fmt(sx)} ${fmt(sy)} $smooth ${fmt(w)} ${fmt(h)} ${fmt(oobScale)} $pollHz")

    fun configRecoil(active: Boolean, rx: Int, ry: Int, speed: Int, limit: Int, dpi: Float) =
        send("REC ${if (active) 1 else 0} $rx $ry $speed $limit ${fmt(dpi)}")

    fun setFiring(firing: Boolean) = send("FSTATE ${if (firing) 1 else 0}")

    fun resetAim() = send("ARESET")

    fun clearAll() = send("CLEARALL")

    fun rawMouse(dx: Int, dy: Int) = send("RM $dx $dy")
    fun cleanRam(nexusPkg: String, gamePkg: String) = send("CLEAN $nexusPkg ${if (gamePkg.isBlank()) "none" else gamePkg}")
    fun setDnd(enabled: Boolean) = send("DND ${if (enabled) 1 else 0}")
    fun setGamePerf(gamePkg: String, fps: Int, mode: String) {
        if (gamePkg.isNotBlank()) send("FPS $gamePkg $fps $mode")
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
        send("T $pointerId ${fmt(x)} ${fmt(y)}")
        exec.execute { Thread.sleep(40); onTouchVisual?.invoke(2, pointerId, x, y) }
    }

    fun injectSwipe(x1: Float, y1: Float, x2: Float, y2: Float, duration: Int, pointerId: Int = 9) {
        exec.execute {
            val out = ensureOutput() ?: return@execute
            runCatching {
                val steps = (duration / 12).coerceIn(3, 15)
                onTouchVisual?.invoke(0, pointerId, x1, y1)
                out.write("D $pointerId ${fmt(x1)} ${fmt(y1)}\n".toByteArray()); out.flush()
                for (s in 1..steps) {
                    val t = s.toFloat() / steps
                    val cx = x1 + (x2 - x1) * t; val cy = y1 + (y2 - y1) * t
                    onTouchVisual?.invoke(1, pointerId, cx, cy)
                    out.write("M $pointerId ${fmt(cx)} ${fmt(cy)}\n".toByteArray()); out.flush()
                    Thread.sleep(12)
                }
                out.write("U $pointerId\n".toByteArray()); out.flush()
                onTouchVisual?.invoke(2, pointerId, x2, y2)
            }
        }
    }
}
