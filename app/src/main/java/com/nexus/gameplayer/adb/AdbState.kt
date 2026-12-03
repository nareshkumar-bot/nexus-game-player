package com.nexus.gameplayer.adb

import android.content.Context
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

object AdbState {
    var isDevEnabled by mutableStateOf(false)
    var isUsbDebug by mutableStateOf(false)
    var isWirelessDebug by mutableStateOf(false)
    var pairingPort by mutableIntStateOf(0)
    var connectPort by mutableIntStateOf(0)
    var lastPairingCode by mutableStateOf("")
    var isPaired by mutableStateOf(false)
    var isActivated by mutableStateOf(false)

    fun refreshSystemFlags(ctx: Context) {
        val cr = ctx.contentResolver
        isDevEnabled = Settings.Global.getInt(cr, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1
        isUsbDebug = Settings.Global.getInt(cr, Settings.Global.ADB_ENABLED, 0) == 1
        isWirelessDebug = Settings.Global.getInt(cr, "adb_wifi_enabled", 0) == 1
    }
}
