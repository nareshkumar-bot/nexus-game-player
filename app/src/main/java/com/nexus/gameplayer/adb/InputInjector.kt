package com.nexus.gameplayer.adb

import android.os.Build
import android.util.Log
import java.io.DataOutputStream

object InputInjector {
    private var isAdbInitialized = false
    private var process: Process? = null
    private var os: DataOutputStream? = null

    fun initialize() {
        if (isAdbInitialized) return
        try {
            // Root checks, wireless ADB, PC mode links and interactive bridge initializer
            process = Runtime.getRuntime().exec("su")
            os = DataOutputStream(process!!.outputStream)
            isAdbInitialized = true
            Log.d("NexusInput", "Root input bridge initialization: DONE")
        } catch (e: Exception) {
            try {
                // Symmetrical fallbacks using device configuration values
                process = Runtime.getRuntime().exec("sh")
                os = DataOutputStream(process!!.outputStream)
                isAdbInitialized = true
                Log.w("NexusInput", "Fallback to local adb initialization")
            } catch (ex: Exception) {
                Log.e("NexusInput", "Input initialization failed: ${e.message}")
            }
        }
    }

    fun injectTap(x: Float, y: Float) {
        if (!isAdbInitialized) initialize()
        try {
            os?.writeBytes("input tap $x $y\n")
            os?.flush()
        } catch (e: Exception) {
            Log.e("NexusInput", "Tap injection failed: ${e.message}")
        }
    }

    fun injectSwipe(x1: Float, y1: Float, x2: Float, y2: Float, duration: Int) {
        if (!isAdbInitialized) initialize()
        try {
            os?.writeBytes("input swipe $x1 $y1 $x2 $y2 $duration\n")
            os?.flush()
        } catch (e: Exception) {
            Log.e("NexusInput", "Swipe injection failed")
        }
    }

    fun close() {
        try {
            os?.writeBytes("exit\n")
            os?.flush()
            process?.destroy()
            isAdbInitialized = false
        } catch (e: Exception) {}
    }
}
