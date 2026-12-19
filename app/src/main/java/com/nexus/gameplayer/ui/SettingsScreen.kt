package com.nexus.gameplayer.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexus.gameplayer.data.SensitivityPrefs
import com.nexus.gameplayer.theme.*

@Composable
fun SettingsScreen(isDarkTheme: Boolean, onToggleTheme: () -> Unit) {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("nexus_settings", Context.MODE_PRIVATE) }
    var hapticOn by remember { mutableStateOf(prefs.getBoolean("haptic_on", true)) }
    var showTouch by remember { mutableStateOf(prefs.getBoolean("show_touch", false)) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Settings, null, tint = GamingCyan, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(10.dp))
            Text("SETTINGS", color = PremiumWhite, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
        }

        Spacer(Modifier.height(14.dp))

        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = SurfaceCard), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                SettingToggleRow(Icons.Default.DarkMode, "Dark Gaming Theme", "Deep Midnight dashboard appearance", isDarkTheme) { onToggleTheme() }
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = Color(0xFF263052))
                SettingToggleRow(Icons.Default.Vibration, "Haptic Feedback", "Subtle tactile response on UI actions", hapticOn) {
                    hapticOn = it; prefs.edit().putBoolean("haptic_on", it).apply()
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = Color(0xFF263052))
                SettingToggleRow(Icons.Default.TouchApp, "Show Touch Points", "Display visual dots where touches are injected", showTouch) {
                    showTouch = it; prefs.edit().putBoolean("show_touch", it).apply()
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = SurfaceCard), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                SettingActionRow(Icons.Default.SupportAgent, "Help & Support", "Official Nexus Telegram community") {
                    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/nexusNstudio"))) }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = Color(0xFF263052))
                SettingActionRow(Icons.Default.Policy, "Privacy Policy", "Zero data selling • Local-first engine") {
                    Toast.makeText(ctx, "All keymaps & sensitivity settings stay private on your device.", Toast.LENGTH_LONG).show()
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = Color(0xFF263052))
                SettingActionRow(Icons.Default.Info, "App Information", "Nexus Game Player v1.0 • Engine V3 (DeX Ready)") {}
            }
        }

        Spacer(Modifier.height(14.dp))

        OutlinedButton(
            onClick = {
                SensitivityPrefs.reset(ctx)
                prefs.edit().clear().apply()
                hapticOn = true; showTouch = false
                Toast.makeText(ctx, "All app & sensitivity settings reset to default!", Toast.LENGTH_SHORT).show()
            },
            modifier = Modifier.fillMaxWidth().height(50.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Icon(Icons.Default.RestartAlt, null, tint = Color(0xFFEF4444))
            Spacer(Modifier.width(8.dp))
            Text("RESET APP SETTINGS", color = Color(0xFFEF4444), fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
private fun SettingToggleRow(icon: ImageVector, title: String, sub: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = GamingCyan, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = PremiumWhite, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(sub, color = Color(0xFF94A3B8), fontSize = 11.sp)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SettingActionRow(icon: ImageVector, title: String, sub: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = NeonPurple, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = PremiumWhite, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(sub, color = Color(0xFF94A3B8), fontSize = 11.sp)
        }
        Icon(Icons.Default.ChevronRight, null, tint = Color(0xFF64748B))
    }
}
