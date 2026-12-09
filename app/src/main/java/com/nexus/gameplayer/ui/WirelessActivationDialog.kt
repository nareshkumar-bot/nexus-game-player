package com.nexus.gameplayer.ui

import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.nexus.gameplayer.adb.AdbState
import com.nexus.gameplayer.adb.AdbWirelessManager
import com.nexus.gameplayer.adb.InputInjector
import com.nexus.gameplayer.adb.NexusAdbManager
import java.util.concurrent.Executors

@Composable
fun WirelessActivationDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val lifecycleOwner = LocalLifecycleOwner.current
    var connecting by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        AdbState.refreshSystemFlags(ctx)
        AdbWirelessManager.startDiscovery(ctx)
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                AdbState.refreshSystemFlags(ctx)
                AdbWirelessManager.startDiscovery(ctx)
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(obs)
            AdbWirelessManager.stopDiscovery()
        }
    }

    // Auto-show pairing notification as soon as Wireless Debugging is ON & not yet paired/activated
    LaunchedEffect(AdbState.isWirelessDebug, AdbState.isPaired, AdbState.isActivated) {
        if (AdbState.isWirelessDebug && !AdbState.isActivated && !AdbState.isPaired) {
            AdbWirelessManager.showPairingNotification(ctx)
        }
    }

    LaunchedEffect(AdbState.connectPort) {
        if (AdbState.connectPort > 0 && !AdbState.isActivated && !connecting) {
            connecting = true
            Executors.newSingleThreadExecutor().execute {
                val ok = NexusAdbManager.getInstance(ctx).connectAndOpenShell(AdbState.connectPort)
                Handler(Looper.getMainLooper()).post {
                    connecting = false
                    if (ok) {
                        InputInjector.attachAdb(ctx)
                        AdbState.setPaired(ctx, true)
                        AdbState.isActivated = true
                        Toast.makeText(ctx, "Auto-Connected to Wireless ADB!", Toast.LENGTH_SHORT).show()
                        onDismiss()
                    }
                }
            }
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = colors.background),
            modifier = Modifier.fillMaxWidth(0.94f).wrapContentHeight()
        ) {
            Column(modifier = Modifier.padding(16.dp).verticalScroll(rememberScrollState())) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("WIRELESS ACTIVATION", color = colors.onBackground, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, null, tint = colors.onBackground) }
                }
                Spacer(Modifier.height(10.dp))

                StepCard("1. Turn On \"Developer Options\"", AdbState.isDevEnabled, "TURN ON") {
                    ctx.startActivity(Intent(Settings.ACTION_DEVICE_INFO_SETTINGS))
                }
                StepCard("2. Turn On \"USB Debugging\"", AdbState.isUsbDebug, "TURN ON") {
                    runCatching { ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) }
                        .onFailure { ctx.startActivity(Intent(Settings.ACTION_SETTINGS)) }
                }
                StepCard("3. Turn On \"Wireless Debugging\"", AdbState.isWirelessDebug, "TURN ON") {
                    AdbWirelessManager.startDiscovery(ctx)
                    if (!AdbState.isPaired) AdbWirelessManager.showPairingNotification(ctx)
                    runCatching { ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) }
                        .onFailure { ctx.startActivity(Intent(Settings.ACTION_SETTINGS)) }
                }
                StepCard("4. Open Settings to Pair (Notification Input)", AdbState.isPaired, "PAIR") {
                    AdbWirelessManager.startDiscovery(ctx)
                    AdbWirelessManager.showPairingNotification(ctx)
                    Toast.makeText(ctx, "Pair with pairing code kholo aur Notification mein 6-digit code daalo!", Toast.LENGTH_LONG).show()
                    runCatching { ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) }
                }
                val portReady = AdbState.connectPort > 0
                val portLabel = if (portReady) "PORT ${AdbState.connectPort}" else "WAITING"
                StepCard("5. Auto Port Detection (Wireless ADB)", portReady, portLabel) {
                    AdbWirelessManager.startDiscovery(ctx)
                    Toast.makeText(ctx, "Scanning Wireless Debugging connect port...", Toast.LENGTH_SHORT).show()
                }
                StepCard("6. Tap to Activate Nexus Engine", AdbState.isActivated, if (connecting) "..." else "ACTIVATE") {
                    if (!portReady) {
                        Toast.makeText(ctx, "Step 5 port detect hone ka wait karo", Toast.LENGTH_SHORT).show()
                        return@StepCard
                    }
                    connecting = true
                    Executors.newSingleThreadExecutor().execute {
                        val mgr = NexusAdbManager.getInstance(ctx)
                        val ok = mgr.connectAndOpenShell(AdbState.connectPort)
                        Handler(Looper.getMainLooper()).post {
                            connecting = false
                            if (ok) {
                                InputInjector.attachAdb(ctx)
                                AdbState.setPaired(ctx, true)
                                AdbState.isActivated = true
                                Toast.makeText(ctx, "Nexus Wireless ADB Connected!", Toast.LENGTH_SHORT).show()
                                onDismiss()
                            } else {
                                AdbState.setPaired(ctx, false)
                                AdbState.isActivated = false
                                AdbWirelessManager.showPairingNotification(ctx)
                                Toast.makeText(ctx, "Connection failed! Notification se 6-digit code daal kar pair karo.", Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StepCard(title: String, done: Boolean, btnText: String, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surface),
        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(title, color = colors.onSurface, fontSize = 13.sp, modifier = Modifier.weight(1f).padding(end = 8.dp))
            if (done) {
                IconButton(onClick = onClick, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.CheckCircle, null, tint = Color(0xFF22C55E), modifier = Modifier.size(28.dp))
                }
            } else {
                Button(
                    onClick = onClick,
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.primary)
                ) {
                    Text(btnText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
