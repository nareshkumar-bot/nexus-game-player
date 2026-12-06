package com.nexus.gameplayer.engine

import android.os.Handler
import android.os.Looper
import com.nexus.gameplayer.service.KeymapNode
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import kotlin.math.abs

class MappingEngine(
    private val touch: TouchInjectionEngine,
    private val screenBounds: () -> Pair<Float, Float>,
    private val onCursorUpdate: (x: Float, y: Float, visible: Boolean) -> Unit,
    private val onLockStateChanged: (locked: Boolean) -> Unit
) {
    private val handler = Handler(Looper.getMainLooper())
    private val macroExec = Executors.newCachedThreadPool()
    private val heldKeys = ConcurrentHashMap.newKeySet<String>()
    private val keyPointers = ConcurrentHashMap<String, Int>()

    @Volatile var nodes: List<KeymapNode> = emptyList()
    @Volatile var isPaused: Boolean = false
    @Volatile var isMouseLocked: Boolean = false
        private set

    private var cursorX = 500f
    private var cursorY = 300f
    private var cursorDown = false
    private var viewCurX = 0f
    private var viewCurY = 0f

    fun resetCursorToCenter() {
        val (sw, sh) = screenBounds()
        cursorX = sw / 2f; cursorY = sh / 2f
        onCursorUpdate(cursorX, cursorY, !isMouseLocked)
    }

    private fun keysMatch(saved: String, incoming: String): Boolean {
        if (saved.equals(incoming, true)) return true
        return (saved.equals("R-Ctrl", true) && incoming == "CTRL_RIGHT") ||
            (saved.equals("L-Ctrl", true) && incoming == "CTRL_LEFT") ||
            (saved.equals("R-Alt", true) && incoming == "ALT_RIGHT") ||
            (saved.equals("L-Alt", true) && incoming == "ALT_LEFT")
    }

    private fun pointerIdForKey(key: String): Int = when (key) {
        "Mouse-L" -> 2
        "Mouse-R" -> 3
        "Mouse-M" -> 4
        else -> 5 + (abs(key.hashCode()) % 4)
    }

    fun onKeyEvent(key: String, isDown: Boolean) {
        if (isPaused) return
        touch.logEvent("KEY $key ${if (isDown) "DOWN" else "UP"}")
        if (isDown) {
            if (!heldKeys.add(key)) return // ignore hardware auto-repeat
            updateJoystick()
            handleKeyDown(key)
        } else {
            heldKeys.remove(key)
            updateJoystick()
            handleKeyUp(key)
        }
    }

    fun onMouseMove(dx: Int, dy: Int) {
        if (isPaused) return
        val (sw, sh) = screenBounds()
        if (!isMouseLocked) {
            cursorX = (cursorX + dx * 1.3f).coerceIn(0f, sw)
            cursorY = (cursorY + dy * 1.3f).coerceIn(0f, sh)
            if (cursorDown) touch.pointerMove(2, cursorX, cursorY)
            onCursorUpdate(cursorX, cursorY, true)
        } else {
            val vNode = nodes.firstOrNull { it.kind == "VIEW" } ?: return
            val cx = vNode.x + 67f; val cy = vNode.y + 67f
            if (!touch.isPointerActive(1)) {
                viewCurX = cx; viewCurY = cy
                touch.pointerDown(1, cx, cy)
            }
            viewCurX += dx * (vNode.sensX / 150f)
            viewCurY += dy * (vNode.sensY / 150f)
            if (viewCurX < 60f || viewCurX > sw - 60f || viewCurY < 60f || viewCurY > sh - 60f) {
                touch.pointerUp(1)
                viewCurX = cx; viewCurY = cy
                touch.pointerDown(1, cx, cy)
            } else {
                touch.pointerMove(1, viewCurX, viewCurY)
            }
        }
    }

    fun onMouseWheel(delta: Int) {
        if (isPaused) return
        val sc = nodes.firstOrNull { it.kind == "SCROLL" } ?: return
        touch.swipe(9, sc.x + 67f, sc.y + 67f, sc.x + 67f, sc.y + 67f + if (delta > 0) -140f else 140f, 80)
    }

    private fun updateJoystick() {
        val joy = nodes.firstOrNull { it.kind == "JOYSTICK" } ?: return
        var dx = 0f; var dy = 0f
        val dist = (joy.radius * 0.65f).coerceIn(70f, 180f)
        if (heldKeys.any { keysMatch(joy.keyUp, it) }) dy -= dist
        if (heldKeys.any { keysMatch(joy.keyDown, it) }) dy += dist
        if (heldKeys.any { keysMatch(joy.keyLeft, it) }) dx -= dist
        if (heldKeys.any { keysMatch(joy.keyRight, it) }) dx += dist
        val cx = joy.x + (joy.radius / 2f) + 25f
        val cy = joy.y + (joy.radius / 2f) + 25f

        if (dx != 0f || dy != 0f) {
            if (!touch.isPointerActive(0)) {
                touch.pointerDown(0, cx, cy)
                handler.postDelayed({ if (touch.isPointerActive(0)) touch.pointerMove(0, cx + dx * 0.5f, cy + dy * 0.5f) }, 16L)
                handler.postDelayed({ if (touch.isPointerActive(0)) touch.pointerMove(0, cx + dx, cy + dy) }, 32L)
            } else {
                touch.pointerMove(0, cx + dx, cy + dy)
            }
        } else if (touch.isPointerActive(0)) {
            touch.pointerUp(0)
        }
    }

    private fun toggleMouseLock() {
        isMouseLocked = !isMouseLocked
        if (!isMouseLocked) touch.pointerUp(1)
        if (cursorDown) { touch.pointerUp(2); cursorDown = false }
        onCursorUpdate(cursorX, cursorY, !isMouseLocked)
        onLockStateChanged(isMouseLocked)
    }

    private fun handleKeyDown(key: String) {
        if (nodes.any { it.kind == "VIEW" && keysMatch(it.label, key) }) {
            toggleMouseLock(); return
        }
        if (!isMouseLocked && key == "Mouse-L") {
            cursorDown = true
            touch.pointerDown(2, cursorX, cursorY)
            return
        }
        val m = nodes.firstOrNull { it.kind != "JOYSTICK" && keysMatch(it.label, key) } ?: return
        if (m.resetView) touch.pointerUp(1)
        if (m.resetJoy) touch.pointerUp(0)
        if (m.switchMouse) toggleMouseLock()

        val cx = m.x + 67f; val cy = m.y + 67f
        val pid = pointerIdForKey(key)
        when {
            m.kind == "SWIPE" -> touch.swipe(9, cx, cy, m.endX + 36f, m.endY + 36f, m.swipeSpeed)
            m.touchMode == "Crazy Tap" -> macroExec.execute {
                repeat(3) { touch.tap(pid, cx, cy); Thread.sleep(m.tapInterval.toLong().coerceAtLeast(25L)) }
            }
            m.touchMode == "Tap" -> touch.tap(pid, cx, cy)
            else -> {
                keyPointers[key] = pid
                touch.pointerDown(pid, cx, cy)
            }
        }
    }

    private fun handleKeyUp(key: String) {
        if (!isMouseLocked && key == "Mouse-L" && cursorDown) {
            touch.pointerUp(2); cursorDown = false; return
        }
        val pid = keyPointers.remove(key) ?: return
        touch.pointerUp(pid)
    }

    fun stopAndReleaseAll() {
        heldKeys.clear()
        keyPointers.clear()
        cursorDown = false
        isMouseLocked = false
        touch.releaseAll()
        onLockStateChanged(false)
    }
}
