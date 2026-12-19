package com.nexus.gameplayer.data

import android.content.Context
import android.hardware.input.InputManager
import android.os.Build
import android.view.InputDevice

data class ConnectedInputInfo(
    val mouseName: String? = null,
    val keyboardName: String? = null,
    val connectionType: String = "None"
) {
    val hasMouse: Boolean get() = mouseName != null
    val hasKeyboard: Boolean get() = keyboardName != null
}

object DeviceMonitor {
    fun scan(ctx: Context): ConnectedInputInfo {
        val im = ctx.getSystemService(Context.INPUT_SERVICE) as InputManager
        var mouse: String? = null
        var kbd: String? = null
        var isExt = false

        for (id in im.inputDeviceIds) {
            val dev = im.getInputDevice(id) ?: continue
            if (dev.isVirtual) continue
            val external = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) dev.isExternal else true
            if (!external) continue
            val src = dev.sources
            if (mouse == null && (src and InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE) {
                mouse = dev.name
                isExt = true
            }
            if (kbd == null && (src and InputDevice.SOURCE_KEYBOARD) == InputDevice.SOURCE_KEYBOARD &&
                dev.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC) {
                kbd = dev.name
                isExt = true
            }
        }
        val connType = when {
            !isExt -> "None"
            (mouse ?: kbd ?: "").contains("bluetooth", ignoreCase = true) -> "Bluetooth"
            else -> "USB / OTG"
        }
        return ConnectedInputInfo(mouseName = mouse, keyboardName = kbd, connectionType = connType)
    }
}
