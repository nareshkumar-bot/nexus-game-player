package com.nexus.gameplayer.adb

import android.content.Context
import java.util.concurrent.Executors

object InputInjector {
    private val exec = Executors.newSingleThreadExecutor()
    private var adbManager: NexusAdbManager? = null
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
            val cmd = "CLASSPATH=\$(pm path com.nexus.gameplayer | head -n 1 | sed 's/package://') app_process / com.nexus.gameplayer.server.NexusTouchServer"
            mgr.execShell(cmd)
        }
    }

    fun resetServerState() { serverStarted = false }

    private fun send(line: String) {
        val mgr = adbManager ?: return
        if (!mgr.isConnected) return
        if (!serverStarted) startTouchServer()
        exec.execute { mgr.execShell(line) }
    }

    fun down(pointerId: Int, x: Float, y: Float) = send("D $pointerId ${x.toInt()} ${y.toInt()}")
    fun move(pointerId: Int, x: Float, y: Float) = send("M $pointerId ${x.toInt()} ${y.toInt()}")
    fun up(pointerId: Int) = send("U $pointerId")
    fun injectTap(x: Float, y: Float, pointerId: Int = 2) = send("T $pointerId ${x.toInt()} ${y.toInt()}")

    fun injectSwipe(x1: Float, y1: Float, x2: Float, y2: Float, duration: Int, pointerId: Int = 3) {
        exec.execute {
            val mgr = adbManager ?: return@execute
            if (!mgr.isConnected) return@execute
            val steps = (duration / 15).coerceIn(3, 20)
            mgr.execShell("D $pointerId ${x1.toInt()} ${y1.toInt()}")
            for (s in 1..steps) {
                val t = s.toFloat() / steps
                val cx = x1 + (x2 - x1) * t
                val cy = y1 + (y2 - y1) * t
                mgr.execShell("M $pointerId ${cx.toInt()} ${cy.toInt()}")
                Thread.sleep(15)
            }
            mgr.execShell("U $pointerId")
        }
    }
}
