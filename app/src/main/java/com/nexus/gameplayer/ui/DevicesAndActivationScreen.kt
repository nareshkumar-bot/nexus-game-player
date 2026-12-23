package com.nexus.gameplayer.ui

import android.widget.Toast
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
import com.nexus.gameplayer.data.DeviceMonitor
import com.nexus.gameplayer.theme.*

@Composable
fun DevicesAndActivationScreen(onOpenActivation: () -> Unit) {
    val ctx = LocalContext.current
    val liveInfo = DeviceMonitor.rememberLive(ctx)
    var info by remember { mutableStateOf(liveInfo) }
    androidx.compose.runtime.LaunchedEffect(liveInfo) { info = liveInfo }
    val isActivated = AdbState.isActivated

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Devices, null, tint = GamingCyan, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("DEVICES & ENGINE", color = PremiumWhite, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
                Text("Connection Type: ${info.connectionType}", color = Color(0xFF94A3B8), fontSize = 11.sp)
            }
            IconButton(onClick = {
                info = DeviceMonitor.scan(ctx)
                Toast.makeText(ctx, "Devices refreshed", Toast.LENGTH_SHORT).show()
            }) {
                Icon(Icons.Default.Refresh, null, tint = GamingCyan)
            }
        }

        Spacer(Modifier.height(14.dp))

        // Engine Status Card
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceCard),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.5.dp, if (isActivated) GamingGreen else ElectricBlue, RoundedCornerShape(20.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(12.dp).clip(CircleShape)
                            .background(if (isActivated) GamingGreen else Color(0xFFF59E0B))
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        if (isActivated) "NEXUS ENGINE ACTIVE (0ms READY)" else "ENGINE STANDBY • ACTIVATION REQUIRED",
                        color = if (isActivated) GamingGreen else PremiumWhite,
                        fontSize = 13.sp, fontWeight = FontWeight.ExtraBold
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onOpenActivation,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue)
                    ) {
                        Text(if (isActivated) "RECONNECT" else "ACTIVATE", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    if (isActivated) {
                        OutlinedButton(
                            onClick = {
                                NexusAdbManager.getInstance(ctx).stopKeyListener(true)
                                InputInjector.resetServerState()
                                AdbState.isActivated = false
                                Toast.makeText(ctx, "Engine disconnected", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("DISCONNECT", color = Color(0xFFEF4444), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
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
    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = SurfaceCard), modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(46.dp).clip(CircleShape)
                    .background(Brush.linearGradient(if (connected) listOf(ElectricBlue, GamingCyan) else listOf(Color(0xFF334155), Color(0xFF1E293B)))),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = PremiumWhite, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = Color(0xFF94A3B8), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(deviceName, color = PremiumWhite, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
            Text(
                badge,
                color = if (connected) Color.Black else Color(0xFF94A3B8),
                fontSize = 10.sp, fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.clip(RoundedCornerShape(8.dp))
                    .background(if (connected) GamingGreen else Color(0xFF1E293B))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}
