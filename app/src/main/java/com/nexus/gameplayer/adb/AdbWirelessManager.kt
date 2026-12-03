package com.nexus.gameplayer.adb

import android.app.*
import android.content.Context
import android.content.Intent
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo

object AdbWirelessManager {
    const val KEY_PAIR_CODE = "key_pair_code"
    private const val CH_ID = "nexus_adb_pair"
    private const val NOTIF_ID = 909
    private var nsdManager: NsdManager? = null
    private var pairListener: NsdManager.DiscoveryListener? = null
    private var connListener: NsdManager.DiscoveryListener? = null

    fun showPairingNotification(ctx: Context) {
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel(CH_ID, "Wireless ADB Pairing", NotificationManager.IMPORTANCE_HIGH))

        val remoteInput = RemoteInput.Builder(KEY_PAIR_CODE).setLabel("Enter 6-digit pairing code").build()
        val intent = Intent(ctx, AdbPairingReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            ctx, 101, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        )
        val action = Notification.Action.Builder(null, "Pairing code", pi)
            .addRemoteInput(remoteInput)
            .build()

        val notif = Notification.Builder(ctx, CH_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Nexus Game Player")
            .setContentText("Expand this notification to enter pairing code")
            .addAction(action)
            .setOngoing(true)
            .build()
        nm.notify(NOTIF_ID, notif)
    }

    fun cancelNotification(ctx: Context) {
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(NOTIF_ID)
    }

    fun startDiscovery(ctx: Context) {
        stopDiscovery()
        val mgr = ctx.getSystemService(Context.NSD_SERVICE) as NsdManager
        nsdManager = mgr
        pairListener = makeListener(mgr) { port -> AdbState.pairingPort = port }
        connListener = makeListener(mgr) { port -> AdbState.connectPort = port }
        runCatching { mgr.discoverServices("_adb-tls-pairing._tcp.", NsdManager.PROTOCOL_DNS_SD, pairListener) }
        runCatching { mgr.discoverServices("_adb-tls-connect._tcp.", NsdManager.PROTOCOL_DNS_SD, connListener) }
    }

    fun stopDiscovery() {
        val mgr = nsdManager ?: return
        pairListener?.let { runCatching { mgr.stopServiceDiscovery(it) } }
        connListener?.let { runCatching { mgr.stopServiceDiscovery(it) } }
        pairListener = null; connListener = null
    }

    private fun makeListener(mgr: NsdManager, onPort: (Int) -> Unit) = object : NsdManager.DiscoveryListener {
        override fun onDiscoveryStarted(regType: String) {}
        override fun onServiceFound(service: NsdServiceInfo) {
            runCatching {
                mgr.resolveService(service, object : NsdManager.ResolveListener {
                    override fun onResolveFailed(si: NsdServiceInfo, code: Int) {}
                    override fun onServiceResolved(si: NsdServiceInfo) {
                        if (si.port > 0) onPort(si.port)
                    }
                })
            }
        }
        override fun onServiceLost(service: NsdServiceInfo) {}
        override fun onDiscoveryStopped(serviceType: String) {}
        override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {}
        override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
    }
}
