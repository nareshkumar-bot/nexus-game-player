package com.nexus.gameplayer.adb

import android.content.Context
import android.util.Log
import java.io.DataOutputStream
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

object InputInjector {
    // Small queue with DiscardOldestPolicy so ADB shell NEVER jams or lags
    private val tapExec = ThreadPoolExecutor(
        1, 1, 0L, TimeUnit.MILLISECONDS,
        ArrayBlockingQueue(4), ThreadPoolExecutor.DiscardOldestPolicy()
    )
    private var adbManager: NexusAdbManager? = null
    private var rootOs: DataOutputStream? = null

    fun attachAdb(ctx: Context) { adbManager = NexusAdbManager.getInstance(ctx) }

    fun initialize() {
        runCatching { rootOs = DataOutputStream(Runtime.getRuntime().exec("su").outputStream) }
            .onFailure { Log.w("NexusInput", "Using Wireless ADB") }
    }

    private fun runCmd(cmd: String) {
        tapExec.execute {
            val mgr = adbManager
            if (mgr != null && mgr.isConnected) mgr.execShell(cmd)
            else runCatching { rootOs?.writeBytes("$cmd\n"); rootOs?.flush() }
        }
    }

    fun injectTap(x: Float, y: Float) = runCmd("input tap ${x.toInt()} ${y.toInt()}")

    fun injectSwipe(x1: Float, y1: Float, x2: Float, y2: Float, duration: Int) =
        runCmd("input swipe ${x1.toInt()} ${y1.toInt()} ${x2.toInt()} ${y2.toInt()} $duration")
}
