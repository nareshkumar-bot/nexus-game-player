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

    fun injectTap(x: Float, y: Float, pointerId: Int = 2) {
        val mgr = adbManager ?: return
        if (!mgr.isConnected) return
        exec.execute { mgr.execShell("input tap ${x.toInt()} ${y.toInt()}") }
    }

    fun injectSwipe(x1: Float, y1: Float, x2: Float, y2: Float, duration: Int, pointerId: Int = 3) {
        val mgr = adbManager ?: return
        if (!mgr.isConnected) return
        val dur = duration.coerceIn(25, 300)
        exec.execute { mgr.execShell("input swipe ${x1.toInt()} ${y1.toInt()} ${x2.toInt()} ${y2.toInt()} $dur") }
    }

    fun down(pointerId: Int, x: Float, y: Float) = injectTap(x, y, pointerId)
    fun move(pointerId: Int, x: Float, y: Float) {}
    fun up(pointerId: Int) {}
}
