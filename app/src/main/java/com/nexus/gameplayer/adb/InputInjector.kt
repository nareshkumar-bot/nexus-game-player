package com.nexus.gameplayer.adb

import android.content.Context
import android.util.Log
import java.io.DataOutputStream
import java.util.concurrent.Executors

object InputInjector {
    private val executor = Executors.newSingleThreadExecutor()
    private var adbManager: NexusAdbManager? = null
    private var rootOs: DataOutputStream? = null

    fun attachAdb(ctx: Context) { adbManager = NexusAdbManager.getInstance(ctx) }

    fun initialize() {
        runCatching { rootOs = DataOutputStream(Runtime.getRuntime().exec("su").outputStream) }
            .onFailure { Log.w("NexusInput", "Using Wireless ADB") }
    }

    private fun runCmd(cmd: String) {
        executor.execute {
            val mgr = adbManager
            if (mgr != null && mgr.isConnected) mgr.execShell(cmd)
            else runCatching { rootOs?.writeBytes("$cmd\n"); rootOs?.flush() }
        }
    }

    fun injectTap(x: Float, y: Float) = runCmd("input tap ${x.toInt()} ${y.toInt()}")

    fun injectSwipe(x1: Float, y1: Float, x2: Float, y2: Float, duration: Int) =
        runCmd("input swipe ${x1.toInt()} ${y1.toInt()} ${x2.toInt()} ${y2.toInt()} $duration")

    fun injectMotion(action: String, x: Float, y: Float) =
        runCmd("input motionevent $action ${x.toInt()} ${y.toInt()}")
}
