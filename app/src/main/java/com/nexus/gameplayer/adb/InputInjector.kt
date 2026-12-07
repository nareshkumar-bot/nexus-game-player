package com.nexus.gameplayer.adb

import android.content.Context
import java.util.concurrent.Executors

object InputInjector {
    private val exec = Executors.newSingleThreadExecutor()
    private var adbManager: NexusAdbManager? = null

    fun attachAdb(ctx: Context) {
        adbManager = NexusAdbManager.getInstance(ctx)
    }

    fun startTouchServer() {}
    fun resetServerState() {}

    private fun runCmd(cmd: String) {
        val mgr = adbManager ?: return
        if (!mgr.isConnected) return
        exec.execute { mgr.execShell(cmd) }
    }

    fun down(pointerId: Int, x: Float, y: Float) =
        runCmd("input motionevent DOWN ${x.toInt()} ${y.toInt()}")

    fun move(pointerId: Int, x: Float, y: Float) =
        runCmd("input motionevent MOVE ${x.toInt()} ${y.toInt()}")

    fun up(pointerId: Int, x: Float = 0f, y: Float = 0f) =
        runCmd("input motionevent UP ${x.toInt()} ${y.toInt()}")

    fun injectTap(x: Float, y: Float, pointerId: Int = 2) =
        runCmd("input tap ${x.toInt()} ${y.toInt()}")

    fun injectSwipe(x1: Float, y1: Float, x2: Float, y2: Float, duration: Int, pointerId: Int = 3) {
        val dur = duration.coerceIn(25, 300)
        runCmd("input swipe ${x1.toInt()} ${y1.toInt()} ${x2.toInt()} ${y2.toInt()} $dur")
    }
}
