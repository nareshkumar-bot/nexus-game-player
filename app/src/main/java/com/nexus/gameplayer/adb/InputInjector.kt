package com.nexus.gameplayer.adb

import android.content.Context
import io.github.muntashirakon.adb.AdbStream
import java.io.OutputStream
import java.util.concurrent.Executors

object InputInjector {
    private val exec = Executors.newSingleThreadExecutor()
    private var adbManager: NexusAdbManager? = null
    private var touchStream: AdbStream? = null
    private var touchOut: OutputStream? = null
    @Volatile private var serverStarted = false

    fun attachAdb(ctx: Context) {
        adbManager = NexusAdbManager.getInstance(ctx)
        startTouchServer()
    }

    fun startTouchServer() {
        val mgr = adbManager ?: return
        if (!mgr.isConnected || serverStarted) return
        serverStarted = true
        exec.execute {
            runCatching {
                touchStream?.close()
                val stream = mgr.openStream("shell:")
                val out = stream.openOutputStream()
                val cmd = "CLASSPATH=\$(pm path com.nexus.gameplayer | head -n 1 | sed 's/package://') app_process / com.nexus.gameplayer.server.NexusTouchServer\n"
                out.write(cmd.toByteArray())
                out.flush()
                touchStream = stream
                touchOut = out
            }.onFailure {
                serverStarted = false
            }
        }
    }

    fun resetServerState() {
        serverStarted = false
        runCatching { touchStream?.close() }
        touchStream = null
        touchOut = null
    }

    private fun send(line: String) {
        val mgr = adbManager ?: return
        if (!mgr.isConnected) return
        if (!serverStarted || touchStream == null || touchStream!!.isClosed) startTouchServer()
        exec.execute {
            runCatching {
                touchOut?.apply {
                    write("$line\n".toByteArray())
                    flush()
                }
            }.onFailure {
                serverStarted = false
            }
        }
    }

    fun down(pointerId: Int, x: Float, y: Float) = send("D $pointerId ${x.toInt()} ${y.toInt()}")
    fun move(pointerId: Int, x: Float, y: Float) = send("M $pointerId ${x.toInt()} ${y.toInt()}")
    fun up(pointerId: Int, x: Float = 0f, y: Float = 0f) = send("U $pointerId")
    fun injectTap(x: Float, y: Float, pointerId: Int = 2) = send("T $pointerId ${x.toInt()} ${y.toInt()}")

    fun injectSwipe(x1: Float, y1: Float, x2: Float, y2: Float, duration: Int, pointerId: Int = 9) {
        exec.execute {
            val out = touchOut ?: return@execute
            runCatching {
                val steps = (duration / 12).coerceIn(3, 15)
                out.write("D $pointerId ${x1.toInt()} ${y1.toInt()}\n".toByteArray()); out.flush()
                for (s in 1..steps) {
                    val t = s.toFloat() / steps
                    val cx = (x1 + (x2 - x1) * t).toInt()
                    val cy = (y1 + (y2 - y1) * t).toInt()
                    out.write("M $pointerId $cx $cy\n".toByteArray()); out.flush()
                    Thread.sleep(12)
                }
                out.write("U $pointerId\n".toByteArray()); out.flush()
            }
        }
    }
}
