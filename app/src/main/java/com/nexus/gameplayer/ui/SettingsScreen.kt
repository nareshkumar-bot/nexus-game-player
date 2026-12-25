package com.nexus.gameplayer.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexus.gameplayer.data.SensitivityPrefs
import com.nexus.gameplayer.theme.LocalNexusGlass

@Composable
fun SettingsScreen(isFireMode: Boolean, onToggleTheme: (Boolean) -> Unit) {
    val ctx = LocalContext.current
    val glass = LocalNexusGlass.current
    val prefs = remember { ctx.getSharedPreferences("nexus_settings", Context.MODE_PRIVATE) }
    var hapticOn by remember { mutableStateOf(prefs.getBoolean("haptic_on", true)) }
    var showTouch by remember { mutableStateOf(prefs.getBoolean("show_touch", false)) }
    var pointerSpeed by remember { mutableIntStateOf(prefs.getInt("mouse_pointer_speed", 100)) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .padding(bottom = 24.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(glass.accentSoft)
                    .border(1.2.dp, glass.glassBorder, RoundedCornerShape(15.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Settings, null, tint = glass.accent, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text("SETTINGS", color = glass.textPrimary, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
                Text(
                    if (isFireMode) "Fire Inferno Edition Active" else "Crystal Water Edition Active",
                    color = glass.accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // Dedicated Water & Fire Design Selector Card
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("VISUAL ELEMENT THEME", color = glass.textSecondary, fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.8.sp)
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ThemeChoiceCard(
                        title = "WATER",
                        sub = "Live Aqua Bubbles",
                        icon = Icons.Default.WaterDrop,
                        selected = !isFireMode,
                        activeGrad = listOf(Color(0xFF28EAFF), Color(0xFF1A78FF)),
                        modifier = Modifier.weight(1f)
                    ) { onToggleTheme(false) }

                    ThemeChoiceCard(
                        title = "FIRE",
                        sub = "Live Burning Flames",
                        icon = Icons.Default.LocalFireDepartment,
                        selected = isFireMode,
                        activeGrad = listOf(Color(0xFFFFA826), Color(0xFFFF3D00)),
                        modifier = Modifier.weight(1f)
                    ) { onToggleTheme(true) }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = glass.glassBorder.copy(alpha = 0.3f))
                SettingToggleRow(Icons.Default.Vibration, "Haptic Feedback", "Subtle tactile response on UI actions", hapticOn) {
                    hapticOn = it; prefs.edit().putBoolean("haptic_on", it).apply()
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = glass.glassBorder.copy(alpha = 0.3f))
                SettingToggleRow(Icons.Default.TouchApp, "Show Touch Points", "Display visual dots where touches are injected", showTouch) {
                    showTouch = it; prefs.edit().putBoolean("show_touch", it).apply()
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = glass.glassBorder.copy(alpha = 0.3f))
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Mouse, null, tint = glass.accent, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Mouse Pointer Speed", color = glass.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text("Fixed 1:1 cursor speed (separate from View aim)", color = glass.textSecondary, fontSize = 11.sp)
                    }
                    Text("${pointerSpeed}%", color = glass.accent, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                }
                Slider(
                    value = pointerSpeed.toFloat(),
                    onValueChange = {
                        val v = (it.toInt() / 5) * 5
                        pointerSpeed = v.coerceIn(10, 300)
                        prefs.edit().putInt("mouse_pointer_speed", pointerSpeed).apply()
                    },
                    valueRange = 10f..300f,
                    colors = SliderDefaults.colors(thumbColor = glass.accent, activeTrackColor = glass.accent)
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                SettingActionRow(Icons.Default.SupportAgent, "Help & Support", "Official Nexus Telegram community") {
                    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/nexusNstudio"))) }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = glass.glassBorder.copy(alpha = 0.3f))
                SettingActionRow(Icons.Default.Policy, "Privacy Policy", "Zero data selling • Local-first engine") {
                    Toast.makeText(ctx, "All keymaps & sensitivity settings stay private on your device.", Toast.LENGTH_LONG).show()
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = glass.glassBorder.copy(alpha = 0.3f))
                SettingActionRow(Icons.Default.Info, "App Information", "Nexus Game Player • Water & Fire Edition") {}
            }
        }

        Spacer(Modifier.height(14.dp))

        OutlinedButton(
            onClick = {
                SensitivityPrefs.reset(ctx)
                prefs.edit().clear().apply()
                hapticOn = true; showTouch = false; pointerSpeed = 100
                onToggleTheme(false)
                Toast.makeText(ctx, "All app settings reset to default!", Toast.LENGTH_SHORT).show()
            },
            modifier = Modifier.fillMaxWidth().height(50.dp),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.2.dp, Color(0x88EF4444))
        ) {
            Icon(Icons.Default.RestartAlt, null, tint = Color(0xFFFF6B6B))
            Spacer(Modifier.width(8.dp))
            Text("RESET APP SETTINGS", color = Color(0xFFFF6B6B), fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
private fun ThemeChoiceCard(
    title: String,
    sub: String,
    icon: ImageVector,
    selected: Boolean,
    activeGrad: List<Color>,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val glass = LocalNexusGlass.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(
                if (selected) Brush.linearGradient(activeGrad)
                else Brush.verticalGradient(listOf(glass.chipBg, glass.chipBg))
            )
            .border(
                width = if (selected) 1.8.dp else 1.dp,
                color = if (selected) Color.White.copy(alpha = 0.85f) else glass.glassBorder.copy(alpha = 0.5f),
                shape = RoundedCornerShape(20.dp)
            )
            .clickable { onClick() }
            .padding(vertical = 14.dp, horizontal = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, null, tint = if (selected) Color.White else glass.textSecondary, modifier = Modifier.size(26.dp))
        Spacer(Modifier.height(6.dp))
        Text(title, color = if (selected) Color.White else glass.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
        Text(sub, color = if (selected) Color.White.copy(alpha = 0.88f) else glass.textSecondary, fontSize = 10.sp)
    }
}

@Composable
private fun SettingToggleRow(icon: ImageVector, title: String, sub: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val glass = LocalNexusGlass.current
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = glass.accent, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = glass.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(sub, color = glass.textSecondary, fontSize = 11.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = glass.accent)
        )
    }
}

@Composable
private fun SettingActionRow(icon: ImageVector, title: String, sub: String, onClick: () -> Unit) {
    val glass = LocalNexusGlass.current
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = glass.accent, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = glass.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(sub, color = glass.textSecondary, fontSize = 11.sp)
        }
        Icon(Icons.Default.ChevronRight, null, tint = glass.textSecondary)
    }
}
