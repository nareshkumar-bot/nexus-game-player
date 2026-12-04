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
            Toast.makeText(context, "6-digit valid code daalo", Toast.LENGTH_SHORT).show()
            AdbWirelessManager.showPairingNotification(context)
            return
        }

        val port = AdbState.pairingPort
        if (port <= 0) {
            Toast.makeText(context, "Pairing port detect nahi hua! Wireless Debugging dubara ON karo.", Toast.LENGTH_LONG).show()
            return
        }

        val pending = goAsync()
        Executors.newSingleThreadExecutor().execute {
            val mgr = NexusAdbManager.getInstance(context)
            val ok = mgr.pairDevice(port, code)
            Handler(Looper.getMainLooper()).post {
                if (ok) {
                    AdbState.lastPairingCode = code
                    AdbState.isPaired = true
                    AdbWirelessManager.showOpenAppNotification(context, code)
                    Toast.makeText(context, "NexusGamePlayer Paired! Notification tap karo.", Toast.LENGTH_LONG).show()
                } else {
                    Toast.makeText(context, "Pairing failed! Code ya port expire ho gaya, dobara try karo.", Toast.LENGTH_LONG).show()
                    AdbWirelessManager.showPairingNotification(context)
                }
                pending.finish()
            }
        }
    }
}
