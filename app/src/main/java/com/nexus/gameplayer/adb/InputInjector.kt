package com.nexus.gameplayer.adb

import android.content.Context
import android.util.Log
import java.io.DataOutputStream
import java.util.concurrent.Executors

object InputInjector {
    private val executor = Executors.newSingleThreadExecutor()
    private var adbManager: NexusAdbManager? = null
    private var rootOs: DataOutputStream? = null

    fun attachAdb(ctx: Context) {
        adbManager = NexusAdbManager.getInstance(ctx)
    }

    fun initialize() {
        try {
            val p = Runtime.getRuntime().exec("su")
            rootOs = DataOutputStream(p.outputStream)
        } catch (e: Exception) {
            Log.w("NexusInput", "No root, using Wireless ADB")
        }
    }

    fun injectTap(x: Float, y: Float) {
        executor.execute {
            val cmd = "input tap ${x.toInt()} ${y.toInt()}"
            val mgr = adbManager
            if (mgr != null && mgr.isConnected) {
                mgr.execShell(cmd)
            } else {
                runCatching { rootOs?.writeBytes("$cmd\n"); rootOs?.flush() }
            }
        }
    }

    fun injectSwipe(x1: Float, y1: Float, x2: Float, y2: Float, duration: Int) {
        executor.execute {
            val cmd = "input swipe ${x1.toInt()} ${y1.toInt()} ${x2.toInt()} ${y2.toInt()} $duration"
            val mgr = adbManager
            if (mgr != null && mgr.isConnected) {
                mgr.execShell(cmd)
            } else {
                runCatching { rootOs?.writeBytes("$cmd\n"); rootOs?.flush() }
            }
        }
    }
}
