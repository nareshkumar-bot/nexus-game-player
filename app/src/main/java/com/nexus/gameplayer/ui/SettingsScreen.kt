package com.nexus.gameplayer.ui

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexus.gameplayer.service.OverlayPrefs

@Composable
fun SettingsScreen(isDarkTheme: Boolean, onToggleTheme: () -> Unit) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    var perfMode by remember { mutableStateOf(OverlayPrefs.getPerfMode(context)) }
    var showResetConfirm by remember { mutableStateOf(false) }
    val amInfo = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    val totalRamGb = remember { String.format("%.1f GB", ActivityManager.MemoryInfo().also { amInfo.getMemoryInfo(it) }.totalMem / (1024.0 * 1024.0 * 1024.0)) }
    var activationMode by remember { mutableStateOf("Wireless (Inbuilt)") }
    var edgePos by remember { mutableStateOf(OverlayPrefs.getEdge(context)) }
    var showModeDialog by remember { mutableStateOf(false) }
    var showEdgeDialog by remember { mutableStateOf(false) }
    var touchCompat by remember { mutableStateOf(false) }

    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    val memInfo = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
    val totalMb = memInfo.totalMem / (1024 * 1024)
    val availMb = memInfo.availMem / (1024 * 1024)
    val dm = context.resources.displayMetrics

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text("SETTINGS", color = colors.onBackground, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(14.dp))

        Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = colors.surface)) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Dark Mode", color = colors.onSurface, fontSize = 15.sp)
                    Switch(checked = isDarkTheme, onCheckedChange = { onToggleTheme() })
                }
                HorizontalDivider(color = colors.background)
                SettingRow("Floating Icon Position", edgePos) { showEdgeDialog = true }
                HorizontalDivider(color = colors.background)
                SettingRow("Activation Mode", activationMode) { showModeDialog = true }
                HorizontalDivider(color = colors.background)
                SettingRow("Permissions Management", "Overlay") {
                    context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")))
                }
                HorizontalDivider(color = colors.background)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Touch Compatibility Mode", color = colors.onSurface, fontSize = 15.sp)
                    Switch(checked = touchCompat, onCheckedChange = { touchCompat = it })
                }
                HorizontalDivider(color = colors.background)
                SettingRow("Official Telegram", "Join @nexusNstudio") {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/nexusNstudio")))
                }
                HorizontalDivider(color = colors.background)
                SettingRow("Reset All Settings", "") {
                    touchCompat = false; edgePos = "LEFT"; OverlayPrefs.setEdge(context, "LEFT")
                    activationMode = "Wireless (Inbuilt)"
                    Toast.makeText(context, "Settings Reset Done", Toast.LENGTH_SHORT).show()
                }
                HorizontalDivider(color = colors.background)
                SettingRow("App Version", "1.0.0 (Nexus)") {}
            }
        }

        Spacer(Modifier.height(16.dp))

        Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = colors.surface)) {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Model: ${Build.MODEL} | Android ${Build.VERSION.RELEASE} | ${dm.heightPixels}x${dm.widthPixels}", color = colors.onSurfaceVariant, fontSize = 11.sp)
                Spacer(Modifier.height(4.dp))
                Text("Total RAM: ${totalMb}MB | Available: ${availMb}MB", color = colors.onSurfaceVariant, fontSize = 11.sp)
            }
        }
    }

    if (showEdgeDialog) {
        AlertDialog(
            onDismissRequest = { showEdgeDialog = false },
            title = { Text("Floating Icon Position") },
            text = {
                Column {
                    listOf("LEFT", "RIGHT", "TOP", "BOTTOM").forEach { pos ->
                        TextButton(
                            onClick = { edgePos = pos; OverlayPrefs.setEdge(context, pos); showEdgeDialog = false },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(pos) }
                    }
                }
            },
            confirmButton = {}
        )
    }

    if (showModeDialog) {
        AlertDialog(
            onDismissRequest = { showModeDialog = false },
            title = { Text("Select Activation Mode") },
            text = {
                Column {
                    listOf("Wireless (Inbuilt)", "Wired / PC Activation", "Root Activation").forEach { mode ->
                        TextButton(onClick = { activationMode = mode; showModeDialog = false }, modifier = Modifier.fillMaxWidth()) {
                            Text(mode)
                        }
                    }
                }
            },
            confirmButton = {}
        )
    }
}

@Composable
private fun SettingRow(title: String, value: String, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    var perfMode by remember { mutableStateOf(OverlayPrefs.getPerfMode(context)) }
    var showResetConfirm by remember { mutableStateOf(false) }
    val amInfo = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    val totalRamGb = remember { String.format("%.1f GB", ActivityManager.MemoryInfo().also { amInfo.getMemoryInfo(it) }.totalMem / (1024.0 * 1024.0 * 1024.0)) }
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onClick() }.padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(title, color = colors.onSurface, fontSize = 15.sp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (value.isNotEmpty()) Text(value, color = colors.primary, fontSize = 13.sp)
            Icon(Icons.Default.ChevronRight, null, tint = colors.onSurfaceVariant)
        }
    }

}
