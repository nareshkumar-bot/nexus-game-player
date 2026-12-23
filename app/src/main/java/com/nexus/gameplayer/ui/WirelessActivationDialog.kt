package com.nexus.gameplayer.ui

import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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
import com.nexus.gameplayer.adb.RootActivator
import com.nexus.gameplayer.theme.LocalNexusGlass
import java.util.concurrent.Executors

@Composable
fun WirelessActivationDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val glass = LocalNexusGlass.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var connecting by remember { mutableStateOf(false) }
    var rootBusy by remember { mutableStateOf(false) }
    var rootStatus by remember { mutableStateOf(if (RootActivator.hasSuBinary()) "Root binary detected (1-Tap ready)" else "For Magisk / KernelSU / APatch phones") }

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
        Box(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .wrapContentHeight()
                .clip(RoundedCornerShape(28.dp))
                .background(Brush.verticalGradient(listOf(glass.bgTop, glass.bgMid, glass.bgBottom)))
                .border(1.4.dp, glass.glassBorder, RoundedCornerShape(28.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp).verticalScroll(rememberScrollState())) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(glass.accentSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Bolt, null, tint = glass.accent, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("ENGINE ACTIVATION", color = glass.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                            Text("1-Tap Root or Wireless ADB", color = glass.textSecondary, fontSize = 11.sp)
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(34.dp).clip(CircleShape).background(glass.chipBg)
                    ) {
                        Icon(Icons.Default.Close, null, tint = glass.textPrimary, modifier = Modifier.size(18.dp))
                    }
                }

                Spacer(Modifier.height(14.dp))

                // 1-Tap Root Activation Glass Card
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = glass.glassElevated,
                    border = BorderStroke(1.2.dp, glass.accent.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Box(
                                modifier = Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(glass.accentSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Shield, null, tint = glass.accent, modifier = Modifier.size(22.dp))
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("Root Mode (1-Tap)", color = glass.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                                Text(rootStatus, color = glass.textSecondary, fontSize = 11.sp)
                            }
                        }
                        Button(
                            onClick = {
                                if (rootBusy) return@Button
                                rootBusy = true
                                RootActivator.activate(
                                    ctx = ctx,
                                    onProgress = { msg -> rootStatus = msg },
                                    onResult = { ok, msg ->
                                        rootBusy = false
                                        rootStatus = msg
                                        Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
                                        if (ok) onDismiss()
                                    }
                                )
                            },
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (RootActivator.isRootMode && AdbState.isActivated) glass.success else glass.accent
                            )
                        ) {
                            Text(
                                when {
                                    rootBusy -> "..."
                                    RootActivator.isRootMode && AdbState.isActivated -> "ACTIVE"
                                    else -> "ROOT"
                                },
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text(
                    "NO-ROOT WIRELESS ADB",
                    color = glass.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
                )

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
                                AdbState.isActivated = false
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
    val glass = LocalNexusGlass.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = glass.glassSurface,
        border = BorderStroke(1.dp, if (done) glass.success.copy(alpha = 0.45f) else glass.glassBorder),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(title, color = glass.textPrimary, fontSize = 13.sp, modifier = Modifier.weight(1f).padding(end = 8.dp))
            if (done) {
                IconButton(onClick = onClick, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.CheckCircle, null, tint = glass.success, modifier = Modifier.size(26.dp))
                }
            } else {
                Button(
                    onClick = onClick,
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = glass.accent)
                ) {
                    Text(btnText, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
