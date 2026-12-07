package com.nexus.gameplayer.server

import android.os.SystemClock
import android.view.InputDevice
import android.view.InputEvent
import android.view.MotionEvent
import java.io.BufferedReader
import java.io.InputStreamReader
import java.lang.reflect.Method

object NexusTouchServer {
    private val pointers = LinkedHashMap<Int, FloatArray>()
    private var downTime = 0L
    private var imInstance: Any? = null
    private var injectMethod: Method? = null

    @JvmStatic
    fun main(args: Array<String>) {
        initInputManager()
        val reader = BufferedReader(InputStreamReader(System.`in`))
        while (true) {
            val line = reader.readLine() ?: break
            val p = line.trim().split(" ")
            if (p.size < 2) continue
            val id = p[1].toIntOrNull() ?: continue
            when (p[0]) {
                "D" -> if (p.size >= 4) handleDown(id, p[2].toFloat(), p[3].toFloat())
                "M" -> if (p.size >= 4) handleMove(id, p[2].toFloat(), p[3].toFloat())
                "U" -> handleUp(id)
                "T" -> if (p.size >= 4) {
                    handleDown(id, p[2].toFloat(), p[3].toFloat())
                    SystemClock.sleep(12)
                    handleUp(id)
                }
            }
        }
    }

    private fun initInputManager() {
        val classes = listOf(
            "android.hardware.input.InputManagerGlobal",
            "android.hardware.input.InputManager"
        )
        for (clsName in classes) {
            try {
                val cls = Class.forName(clsName)
                val inst = cls.getMethod("getInstance").invoke(null)
                val meth = cls.getMethod("injectInputEvent", InputEvent::class.java, Int::class.javaPrimitiveType)
                imInstance = inst
                injectMethod = meth
                return
            } catch (_: Throwable) {}
        }
    }

    private fun handleDown(id: Int, x: Float, y: Float) {
        val wasEmpty = pointers.isEmpty()
        pointers[id] = floatArrayOf(x, y)
        val now = SystemClock.uptimeMillis()
        if (wasEmpty) downTime = now
        val idx = pointers.keys.indexOf(id)
        val action = if (wasEmpty) MotionEvent.ACTION_DOWN
        else MotionEvent.ACTION_POINTER_DOWN or (idx shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
        dispatch(action, now)
    }

    private fun handleMove(id: Int, x: Float, y: Float) {
        val pt = pointers[id] ?: return
        pt[0] = x; pt[1] = y
        dispatch(MotionEvent.ACTION_MOVE, SystemClock.uptimeMillis())
    }

    private fun handleUp(id: Int) {
        val idx = pointers.keys.indexOf(id)
        if (idx < 0) return
        val now = SystemClock.uptimeMillis()
        val action = if (pointers.size == 1) MotionEvent.ACTION_UP
        else MotionEvent.ACTION_POINTER_UP or (idx shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
        dispatch(action, now)
        pointers.remove(id)
    }

    private fun dispatch(action: Int, eventTime: Long) {
        val count = pointers.size
        if (count == 0) return
        val props = arrayOfNulls<MotionEvent.PointerProperties>(count)
        val coords = arrayOfNulls<MotionEvent.PointerCoords>(count)
        var i = 0
        for ((id, xy) in pointers) {
            props[i] = MotionEvent.PointerProperties().apply {
                this.id = id
                this.toolType = MotionEvent.TOOL_TYPE_FINGER
            }
            coords[i] = MotionEvent.PointerCoords().apply {
                this.x = xy[0]
                this.y = xy[1]
                this.pressure = 1f
                this.size = 1f
            }
            i++
        }
        val ev = MotionEvent.obtain(
            downTime, eventTime, action, count, props, coords,
            0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0
        )
        try {
            injectMethod?.invoke(imInstance, ev, 0)
        } catch (_: Throwable) {
        } finally {
            ev.recycle()
        }
    }
}
