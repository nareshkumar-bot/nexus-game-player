package com.nexus.gameplayer.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexus.gameplayer.service.OverlayPrefs
import com.nexus.gameplayer.theme.LocalNexusGlass
import kotlin.math.roundToInt

@Composable
fun SensitivityScreen() {
    val ctx = LocalContext.current
    val glass = LocalNexusGlass.current

    var smooth by remember { mutableIntStateOf(OverlayPrefs.getSmoothSens(ctx)) }
    var recoilY by remember { mutableIntStateOf(OverlayPrefs.getRecoilStrength(ctx)) }
    var recoilX by remember { mutableIntStateOf(OverlayPrefs.getRecoilX(ctx)) }
    var recoilSpeed by remember { mutableIntStateOf(OverlayPrefs.getRecoilSpeed(ctx)) }
    var recoilLimit by remember { mutableIntStateOf(OverlayPrefs.getRecoilLimit(ctx)) }
    val recKey = remember { OverlayPrefs.getRecoilKey(ctx) }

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
                Icon(Icons.Default.Tune, null, tint = glass.accent, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text("SENSITIVITY PRO", color = glass.textPrimary, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
                Text("Bind trigger key inside game via Floating Sensitivity", color = glass.textSecondary, fontSize = 11.sp)
            }
        }

        Spacer(Modifier.height(14.dp))

        // Option 1: Ultra Smooth Mouse
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Bolt, null, tint = glass.accent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("1. ULTRA SMOOTH MOUSE (0 - 200)", color = glass.accent, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                }
                Spacer(Modifier.height(8.dp))
                EditableSensSlider("Mouse Smoothness", smooth, 0, 200) {
                    smooth = it; OverlayPrefs.setSmoothSens(ctx, it)
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // Option 2: Recoil & Auto Drag (Up/Down + Left/Right + Speed + Limit)
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.GpsFixed, null, tint = glass.accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("2. RECOIL & AUTO DRAG", color = glass.accent, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    Text("Key: $recKey", color = glass.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(8.dp))
                EditableSensSlider("Up / Down (-100 Down / +100 Up)", recoilY, -100, 100) {
                    recoilY = it; OverlayPrefs.setRecoilStrength(ctx, it)
                }
                EditableSensSlider("Left / Right (-100 Left / +100 Right)", recoilX, -100, 100) {
                    recoilX = it; OverlayPrefs.setRecoilX(ctx, it)
                }
                EditableSensSlider("Drag Speed (0 - 1500)", recoilSpeed, 0, 1500) {
                    recoilSpeed = it; OverlayPrefs.setRecoilSpeed(ctx, it)
                }
                EditableSensSlider("Drag Limit (0 = Unlimited • Max 1500)", recoilLimit, 0, 1500) {
                    recoilLimit = it; OverlayPrefs.setRecoilLimit(ctx, it)
                }
                TextButton(onClick = {
                    recoilY = 0; recoilX = 0
                    OverlayPrefs.setRecoilStrength(ctx, 0)
                    OverlayPrefs.setRecoilX(ctx, 0)
                    Toast.makeText(ctx, "Recoil Y & X reset to 0 (OFF)", Toast.LENGTH_SHORT).show()
                }) {
                    Text("RESET UP/DOWN & LEFT/RIGHT TO 0", color = glass.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun EditableSensSlider(label: String, value: Int, min: Int, max: Int, onChange: (Int) -> Unit) {
    val glass = LocalNexusGlass.current
    var text by remember(value) { mutableStateOf(value.toString()) }

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = glass.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).padding(end = 8.dp))
        OutlinedTextField(
            value = text,
            onValueChange = { raw ->
                text = raw
                val parsed = raw.trim().toIntOrNull()
                if (parsed != null) onChange(parsed.coerceIn(min, max))
            },
            singleLine = true,
            textStyle = LocalTextStyle.current.copy(textAlign = TextAlign.Center, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, color = glass.textPrimary),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = glass.accent,
                unfocusedBorderColor = glass.glassBorder,
                focusedContainerColor = glass.chipBg,
                unfocusedContainerColor = glass.chipBg
            ),
            modifier = Modifier.width(84.dp)
        )
    }
    Slider(
        value = value.toFloat().coerceIn(min.toFloat(), max.toFloat()),
        onValueChange = {
            val v = it.roundToInt().coerceIn(min, max)
            text = v.toString()
            onChange(v)
        },
        valueRange = min.toFloat()..max.toFloat(),
        colors = SliderDefaults.colors(thumbColor = glass.accent, activeTrackColor = glass.accent)
    )
}
