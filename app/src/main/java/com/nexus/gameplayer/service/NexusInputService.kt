package com.nexus.gameplayer.service

import android.accessibilityservice.AccessibilityService
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import com.nexus.gameplayer.adb.InputInjector

object ActiveGameState {
    @Volatile var isRunning: Boolean = false
    @Volatile var currentPkg: String = "default"
    @Volatile var cachedNodes: List<KeyNode> = emptyList()
}

class NexusInputService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        InputInjector.attachAdb(applicationContext)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Handled via key event filter
    }

    override fun onInterrupt() {}

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (!ActiveGameState.isRunning) return false
        if (event.action != KeyEvent.ACTION_DOWN) return false

        val nodes = ActiveGameState.cachedNodes
        if (nodes.isEmpty()) return false

        val keyName = KeyEvent.keyCodeToString(event.keyCode).removePrefix("KEYCODE_")

        // 1. Check WASD Joystick Swipe
        val joyNode = nodes.firstOrNull { it.kind == "JOYSTICK" || it.label.equals("WASD", true) }
        if (joyNode != null && keyName in listOf("W", "A", "S", "D")) {
            val cx = joyNode.x + 95f
            val cy = joyNode.y + 85f
            val dist = 110f
            val (tx, ty) = when (keyName) {
                "W" -> cx to (cy - dist)
                "S" -> cx to (cy + dist)
                "A" -> (cx - dist) to cy
                else -> (cx + dist) to cy
            }
            InputInjector.injectSwipe(cx, cy, tx, ty, 120)
            return true
        }

        // 2. Check Mapped Keys (Space, R, M, K1, etc.)
        val matched = nodes.firstOrNull { it.label.equals(keyName, ignoreCase = true) }
        if (matched != null) {
            val cx = matched.x + 95f
            val cy = matched.y + 85f
            if (matched.touchMode == "Crazy Tap") {
                InputInjector.injectTap(cx, cy)
                InputInjector.injectTap(cx, cy)
            } else {
                InputInjector.injectTap(cx, cy)
            }
            return true
        }

        return false
    }
}
