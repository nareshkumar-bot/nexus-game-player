package com.nexus.gameplayer.engine

import android.util.Log
import com.nexus.gameplayer.adb.InputInjector
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedDeque

class TouchInjectionEngine {
    private val activePointers = ConcurrentHashMap<Int, Pair<Float, Float>>()
    private val logs = ConcurrentLinkedDeque<String>()

    fun logEvent(msg: String) {
        val ts = System.currentTimeMillis() % 100000L
        val entry = "[$ts] $msg"
        Log.d("NexusEngine", entry)
        logs.addLast(entry)
        while (logs.size > 40) logs.pollFirst()
    }

    fun getRecentLogs(): List<String> = logs.toList()

    fun pointerDown(id: Int, x: Float, y: Float) {
        activePointers[id] = x to y
        InputInjector.down(id, x, y)
        logEvent("DOWN p=$id (${x.toInt()},${y.toInt()})")
    }

    fun pointerMove(id: Int, x: Float, y: Float) {
        if (!activePointers.containsKey(id)) return
        activePointers[id] = x to y
        InputInjector.move(id, x, y)
    }

    fun pointerUp(id: Int) {
        if (activePointers.remove(id) != null) {
            InputInjector.up(id)
            logEvent("UP p=$id")
        }
    }

    fun tap(id: Int, x: Float, y: Float) {
        InputInjector.injectTap(x, y, id)
        logEvent("TAP p=$id (${x.toInt()},${y.toInt()})")
    }

    fun swipe(id: Int, x1: Float, y1: Float, x2: Float, y2: Float, durationMs: Int) {
        InputInjector.injectSwipe(x1, y1, x2, y2, durationMs, id)
        logEvent("SWIPE p=$id (${x1.toInt()},${y1.toInt()})->(${x2.toInt()},${y2.toInt()})")
    }

    fun isPointerActive(id: Int): Boolean = activePointers.containsKey(id)

    fun releaseAll() {
        val ids = activePointers.keys.toList()
        ids.forEach { id ->
            activePointers.remove(id)
            InputInjector.up(id)
        }
        if (ids.isNotEmpty()) logEvent("RELEASE_ALL count=${ids.size}")
    }
}
