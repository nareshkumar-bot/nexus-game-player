package com.nexus.gameplayer.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.input.InputManager
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.InputDevice
import android.view.KeyEvent
import androidx.compose.runtime.*
import kotlinx.coroutines.delay

data class ConnectedInputInfo(
    val mouseName: String? = null,
    val keyboardName: String? = null,
    val connectionType: String = "None"
) {
    val hasMouse: Boolean get() = mouseName != null
    val hasKeyboard: Boolean get() = keyboardName != null
}

object DeviceMonitor {
    private val internalBlocklist = listOf(
        "uinput", "touchscreen", "sec_touch", "gpio", "qpnp", "pmic",
        "pwrkey", "headset", "jack", "fingerprint", "sensor", "hall", "mtk-kpd"
    )

    private fun isBlockedInternal(name: String): Boolean {
        val low = name.lowercase()
        return internalBlocklist.any { low.contains(it) }
    }

    fun scan(ctx: Context): ConnectedInputInfo {
        val im = ctx.getSystemService(Context.INPUT_SERVICE) as InputManager
        var mouse: String? = null
        var kbd: String? = null
        var isUsb = false
        var isBt = false

        for (id in im.inputDeviceIds) {
            val dev = im.getInputDevice(id) ?: continue
            if (dev.isVirtual) continue
            val name = dev.name ?: ""
            if (isBlockedInternal(name)) continue

            val src = dev.sources
            val isMouseSrc = (src and InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE ||
                (src and InputDevice.SOURCE_MOUSE_RELATIVE) == InputDevice.SOURCE_MOUSE_RELATIVE ||
                (src and InputDevice.SOURCE_TRACKBALL) == InputDevice.SOURCE_TRACKBALL

            val hasAlpha = dev.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC ||
                runCatching {
                    dev.hasKeys(KeyEvent.KEYCODE_W, KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_S, KeyEvent.KEYCODE_D).all { it }
                }.getOrDefault(false)
            val isKbdSrc = (src and InputDevice.SOURCE_KEYBOARD) == InputDevice.SOURCE_KEYBOARD && hasAlpha
            if (!isMouseSrc && !isKbdSrc) continue

            val external = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) dev.isExternal else true
            val looksExternal = external || isMouseSrc || dev.vendorId != 0 || dev.productId != 0
            if (!looksExternal) continue

            if (mouse == null && isMouseSrc) mouse = name.ifBlank { "External Mouse" }
            if (kbd == null && isKbdSrc) kbd = name.ifBlank { "External Keyboard" }

            if (name.contains("bluetooth", true) || name.contains("bt ", true)) isBt = true else isUsb = true
        }

        runCatching {
            val um = ctx.getSystemService(Context.USB_SERVICE) as? UsbManager
            um?.deviceList?.values?.forEach { usb ->
                val label = usb.productName?.takeIf { it.isNotBlank() }
                    ?: usb.manufacturerName?.takeIf { it.isNotBlank() } ?: "USB HID"
                for (i in 0 until usb.interfaceCount) {
                    val intf = usb.getInterface(i)
                    if (intf.interfaceClass == UsbConstants.USB_CLASS_HID) {
                        when (intf.interfaceProtocol) {
                            2 -> { if (mouse == null) mouse = label; isUsb = true }
                            1 -> { if (kbd == null) kbd = label; isUsb = true }
                            else -> {
                                val low = label.lowercase()
                                if (mouse == null && low.contains("mouse")) { mouse = label; isUsb = true }
                                if (kbd == null && (low.contains("key") || low.contains("kbd"))) { kbd = label; isUsb = true }
                            }
                        }
                    }
                }
            }
        }

        val connType = when {
            mouse == null && kbd == null -> "None"
            isUsb && isBt -> "USB + Bluetooth"
            isBt -> "Bluetooth"
            else -> "USB / OTG"
        }
        return ConnectedInputInfo(mouseName = mouse, keyboardName = kbd, connectionType = connType)
    }

    @Composable
    fun rememberLive(ctx: Context): ConnectedInputInfo {
        var info by remember { mutableStateOf(scan(ctx)) }
        DisposableEffect(ctx) {
            val im = ctx.getSystemService(Context.INPUT_SERVICE) as InputManager
            val listener = object : InputManager.InputDeviceListener {
                override fun onInputDeviceAdded(deviceId: Int) { info = scan(ctx) }
                override fun onInputDeviceRemoved(deviceId: Int) { info = scan(ctx) }
                override fun onInputDeviceChanged(deviceId: Int) { info = scan(ctx) }
            }
            im.registerInputDeviceListener(listener, Handler(Looper.getMainLooper()))

            val usbRx = object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) { info = scan(ctx) }
            }
            val filter = IntentFilter().apply {
                addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
                addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    ctx.registerReceiver(usbRx, filter, Context.RECEIVER_EXPORTED)
                } else {
                    ctx.registerReceiver(usbRx, filter)
                }
            }
            onDispose {
                runCatching { im.unregisterInputDeviceListener(listener) }
                runCatching { ctx.unregisterReceiver(usbRx) }
            }
        }
        LaunchedEffect(ctx) {
            while (true) { delay(2000L); info = scan(ctx) }
        }
        return info
    }
}
