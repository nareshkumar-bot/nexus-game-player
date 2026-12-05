package com.nexus.gameplayer.server

import android.os.SystemClock
import android.view.InputDevice
import android.view.InputEvent
import android.view.MotionEvent
import java.io.BufferedReader
import java.io.InputStreamReader
import java.lang.reflect.Method

object NexusTouchServer {
    private var imInstance: Any? = null
    private var injectMethod: Method? = null
    private val pointers = LinkedHashMap<Int, Pair<Float, Float>>()
    private var downTime = 0L

    private fun initInputManager(): Boolean {
        val classes = listOf("android.hardware.input.InputManagerGlobal", "android.hardware.input.InputManager")
        for (clsName in classes) {
            try {
                val cls = Class.forName(clsName)
                val inst = cls.getMethod("getInstance").invoke(null)
                val meth = cls.getMethod("injectInputEvent", InputEvent::class.java, Int::class.javaPrimitiveType)
                imInstance = inst
                injectMethod = meth
                return true
            } catch (_: Exception) {}
        }
        return false
    }

    private fun inject(action: Int) {
        if (pointers.isEmpty()) return
        val now = SystemClock.uptimeMillis()
        val count = pointers.size
        val props = Array(count) { MotionEvent.PointerProperties() }
        val coords = Array(count) { MotionEvent.PointerCoords() }
        var i = 0
        for ((id, pos) in pointers) {
            props[i].id = id
            props[i].toolType = MotionEvent.TOOL_TYPE_FINGER
            coords[i].x = pos.first
            coords[i].y = pos.second
            coords[i].pressure = 1f
            coords[i].size = 1f
            i++
        }
        val ev = MotionEvent.obtain(
            downTime, now, action, count, props, coords,
            0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0
        )
        runCatching { injectMethod?.invoke(imInstance, ev, 0) }
        ev.recycle()
    }

    private fun pointerIndex(id: Int): Int {
        var idx = 0
        for (k in pointers.keys) { if (k == id) return idx; idx++ }
        return 0
    }

    @JvmStatic
    fun main(args: Array<String>) {
        if (!initInputManager()) return
        val br = BufferedReader(InputStreamReader(System.`in`))
        while (true) {
            val line = br.readLine() ?: break
            val p = line.trim().split(" ")
            if (p.size < 2) continue
            val cmd = p[0]
            val id = p[1].toIntOrNull() ?: continue
            when (cmd) {
                "D" -> {
                    val x = p.getOrNull(2)?.toFloatOrNull() ?: continue
                    val y = p.getOrNull(3)?.toFloatOrNull() ?: continue
                    val first = pointers.isEmpty()
                    if (first) downTime = SystemClock.uptimeMillis()
                    pointers[id] = x to y
                    val act = if (first) MotionEvent.ACTION_DOWN else MotionEvent.ACTION_POINTER_DOWN or (pointerIndex(id) shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
                    inject(act)
                }
                "M" -> {
                    if (!pointers.containsKey(id)) continue
                    val x = p.getOrNull(2)?.toFloatOrNull() ?: continue
                    val y = p.getOrNull(3)?.toFloatOrNull() ?: continue
                    pointers[id] = x to y
                    inject(MotionEvent.ACTION_MOVE)
                }
                "U" -> {
                    if (!pointers.containsKey(id)) continue
                    val last = pointers.size == 1
                    val act = if (last) MotionEvent.ACTION_UP else MotionEvent.ACTION_POINTER_UP or (pointerIndex(id) shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
                    inject(act)
                    pointers.remove(id)
                }
                "T" -> {
                    val x = p.getOrNull(2)?.toFloatOrNull() ?: continue
                    val y = p.getOrNull(3)?.toFloatOrNull() ?: continue
                    val first = pointers.isEmpty()
                    if (first) downTime = SystemClock.uptimeMillis()
                    pointers[id] = x to y
                    inject(if (first) MotionEvent.ACTION_DOWN else MotionEvent.ACTION_POINTER_DOWN or (pointerIndex(id) shl MotionEvent.ACTION_POINTER_INDEX_SHIFT))
                    Thread.sleep(25)
                    val last = pointers.size == 1
                    inject(if (last) MotionEvent.ACTION_UP else MotionEvent.ACTION_POINTER_UP or (pointerIndex(id) shl MotionEvent.ACTION_POINTER_INDEX_SHIFT))
                    pointers.remove(id)
                }
            }
        }
    }
}
