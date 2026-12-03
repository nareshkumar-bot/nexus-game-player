package com.nexus.gameplayer.adb

import android.app.RemoteInput
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast

class AdbPairingReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val code = RemoteInput.getResultsFromIntent(intent)
            ?.getCharSequence(AdbWirelessManager.KEY_PAIR_CODE)
            ?.toString()?.trim() ?: ""

        if (code.length == 6 && code.all { it.isDigit() }) {
            AdbState.lastPairingCode = code
            AdbState.isPaired = true
            AdbWirelessManager.cancelNotification(context)
            Toast.makeText(context, "Pairing Code $code Received! Tap ACTIVATE in app.", Toast.LENGTH_LONG).show()
        } else {
            Toast.makeText(context, "6-digit valid code daalo", Toast.LENGTH_SHORT).show()
            AdbWirelessManager.showPairingNotification(context)
        }
    }
}
