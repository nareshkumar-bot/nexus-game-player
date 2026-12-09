package com.nexus.gameplayer.adb

import android.app.RemoteInput
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import java.util.concurrent.Executors

class AdbPairingReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val code = RemoteInput.getResultsFromIntent(intent)
            ?.getCharSequence(AdbWirelessManager.KEY_PAIR_CODE)
            ?.toString()?.trim() ?: ""

        if (code.length != 6 || !code.all { it.isDigit() }) {
            Toast.makeText(context, "Please enter a valid 6-digit pairing code", Toast.LENGTH_SHORT).show()
            AdbWirelessManager.showPairingNotification(context)
            return
        }

        val port = AdbState.pairingPort
        if (port <= 0) {
            Toast.makeText(context, "Pairing port not detected. Toggle Wireless Debugging and retry.", Toast.LENGTH_LONG).show()
            return
        }

        val pending = goAsync()
        Executors.newSingleThreadExecutor().execute {
            val mgr = NexusAdbManager.getInstance(context)
            val ok = mgr.pairDevice(port, code)
            Handler(Looper.getMainLooper()).post {
                if (ok) {
                    AdbState.lastPairingCode = code
                    AdbState.setPaired(context, true)
                    AdbWirelessManager.showOpenAppNotification(context, code)
                    Toast.makeText(context, "NexusGamePlayer paired! Tap notification to return.", Toast.LENGTH_LONG).show()
                } else {
                    Toast.makeText(context, "Pairing failed. Code expired, please try again.", Toast.LENGTH_LONG).show()
                    AdbWirelessManager.showPairingNotification(context)
                }
                pending.finish()
            }
        }
    }
}
