package com.nexus.gameplayer.engine

import android.content.Context
import android.hardware.input.InputManager
import android.view.InputDevice
import com.nexus.gameplayer.adb.NexusAdbManager

data class InputDeviceStatus(
    val keyboardConnected: Boolean,
    val mouseConnected: Boolean,
    val deviceNames: List<String>
)

class InputHandler(private val ctx: Context) {
    @Volatile var isListening = false
        private set

    fun detectDevices(): InputDeviceStatus {
        val im = ctx.getSystemService(Context.INPUT_SERVICE) as InputManager
        var hasKbd = false
        var hasMouse = false
        val names = mutableListOf<String>()
        for (id in im.inputDeviceIds) {
            val dev = im.getInputDevice(id) ?: continue
            if (dev.isVirtual) continue
            val src = dev.sources
            val isKbd = (src and InputDevice.SOURCE_KEYBOARD) == InputDevice.SOURCE_KEYBOARD &&
                dev.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC
            val isMouse = (src and InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE
            if (isKbd) { hasKbd = true; names.add("KBD: ${dev.name}") }
            if (isMouse) { hasMouse = true; names.add("MOUSE: ${dev.name}") }
        }
        return InputDeviceStatus(hasKbd, hasMouse, names)
    }

    fun start(
        onKey: (key: String, isDown: Boolean, timestamp: Long) -> Unit,
        onMouseMove: (dx: Int, dy: Int, timestamp: Long) -> Unit,
        onMouseWheel: (delta: Int, timestamp: Long) -> Unit
    ) {
        if (isListening) return
        isListening = true
        NexusAdbManager.getInstance(ctx).startInputListener(
            onKey = { k, down -> onKey(k, down, System.currentTimeMillis()) },
            onMouseMove = { dx, dy -> onMouseMove(dx, dy, System.currentTimeMillis()) },
            onMouseWheel = { d -> onMouseWheel(d, System.currentTimeMillis()) }
        )
    }

    fun stop() {
        if (!isListening) return
        isListening = false
        NexusAdbManager.getInstance(ctx).stopKeyListener()
    }
}
