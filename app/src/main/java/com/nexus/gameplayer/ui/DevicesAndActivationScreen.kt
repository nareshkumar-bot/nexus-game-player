package com.nexus.gameplayer.ui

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
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexus.gameplayer.adb.AdbState
import com.nexus.gameplayer.adb.InputInjector
import com.nexus.gameplayer.adb.NexusAdbManager
import com.nexus.gameplayer.adb.RootActivator
import com.nexus.gameplayer.data.DeviceMonitor
import com.nexus.gameplayer.theme.LocalNexusGlass
import kotlinx.coroutines.delay

@Composable
fun DevicesAndActivationScreen(onOpenActivation: () -> Unit) {
    val ctx = LocalContext.current
    val glass = LocalNexusGlass.current
    val liveInfo = DeviceMonitor.rememberLive(ctx)
    var info by remember { mutableStateOf(liveInfo) }
    LaunchedEffect(liveInfo) { info = liveInfo }

    var isActivated by remember { mutableStateOf(AdbState.isActivated || InputInjector.daemonReady) }
    var isRootMode by remember { mutableStateOf(RootActivator.isRootMode) }
    var rootBusy by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            isActivated = AdbState.isActivated || InputInjector.daemonReady
            isRootMode = RootActivator.isRootMode
            delay(1000L)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .padding(bottom = 24.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(glass.accentSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Devices, null, tint = glass.accent, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Devices & Engine", color = glass.textPrimary, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
                Text("Connection: ${info.connectionType}", color = glass.textSecondary, fontSize = 11.sp)
            }
            IconButton(
                onClick = {
                    info = DeviceMonitor.scan(ctx)
                    Toast.makeText(ctx, "Devices refreshed", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.clip(CircleShape).background(glass.glassSurface)
            ) {
                Icon(Icons.Default.Refresh, null, tint = glass.accent)
            }
        }

        Spacer(Modifier.height(14.dp))

        // Crystal Glass Engine Status Card (Wireless ADB + 1-Tap Root)
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(11.dp).clip(CircleShape)
                            .background(if (isActivated) glass.success else glass.accent)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        when {
                            isActivated && isRootMode -> "ROOT ENGINE ACTIVE (0ms READY)"
                            isActivated -> "ADB ENGINE ACTIVE (0ms READY)"
                            else -> "ENGINE STANDBY • ACTIVATION REQUIRED"
                        },
                        color = if (isActivated) glass.success else glass.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                Spacer(Modifier.height(14.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onOpenActivation,
                        modifier = Modifier.weight(1f).height(44.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = glass.accent)
                    ) {
                        Icon(Icons.Default.Bolt, null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            if (isActivated) "RECONNECT" else "ADB ACTIVE",
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.sp
                        )
                    }

                    FilledTonalButton(
                        onClick = {
                            if (rootBusy) return@FilledTonalButton
                            rootBusy = true
                            RootActivator.activate(
                                ctx = ctx,
                                onProgress = { msg -> Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show() },
                                onResult = { ok, msg ->
                                    rootBusy = false
                                    isActivated = ok || AdbState.isActivated
                                    isRootMode = RootActivator.isRootMode
                                    Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
                                }
                            )
                        },
                        modifier = Modifier.weight(1f).height(44.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = glass.accentSoft,
                            contentColor = glass.accent
                        )
                    ) {
                        Icon(Icons.Default.Shield, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            if (rootBusy) "STARTING..." else "1-TAP ROOT",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.sp
                        )
                    }
                }

                if (isActivated) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            NexusAdbManager.getInstance(ctx).stopKeyListener(true)
                            InputInjector.resetServerState()
                            AdbState.isActivated = false
                            RootActivator.isRootMode = false
                            isActivated = false
                            isRootMode = false
                            Toast.makeText(ctx, "Engine disconnected", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.fillMaxWidth().height(40.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, Color(0x66EF4444))
                    ) {
                        Text("DISCONNECT ENGINE", color = Color(0xFFEF4444), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        DeviceCard(
            icon = Icons.Default.Mouse,
            title = "GAMING MOUSE",
            deviceName = info.mouseName ?: "No external mouse detected",
            connected = info.hasMouse,
            badge = if (info.hasMouse) info.connectionType else "OFFLINE"
        )

        Spacer(Modifier.height(12.dp))

        DeviceCard(
            icon = Icons.Default.Keyboard,
            title = "GAMING KEYBOARD",
            deviceName = info.keyboardName ?: "No external keyboard detected",
            connected = info.hasKeyboard,
            badge = if (info.hasKeyboard) info.connectionType else "OFFLINE"
        )
    }
}

@Composable
private fun DeviceCard(icon: ImageVector, title: String, deviceName: String, connected: Boolean, badge: String) {
    val glass = LocalNexusGlass.current
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        if (connected) Brush.linearGradient(listOf(glass.accent, Color(0xFFFF9A52)))
                        else Brush.linearGradient(listOf(glass.chipBg, glass.chipBg))
                    )
                    .border(1.dp, glass.glassBorder, RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = if (connected) Color.White else glass.textSecondary, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = glass.textSecondary, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp)
                Text(deviceName, color = glass.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = if (connected) glass.success.copy(alpha = 0.16f) else glass.chipBg
            ) {
                Text(
                    badge,
                    color = if (connected) glass.success else glass.textSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }
}
