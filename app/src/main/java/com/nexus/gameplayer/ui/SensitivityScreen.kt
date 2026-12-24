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
    var hsSpeed by remember { mutableIntStateOf(OverlayPrefs.getHsSpeed(ctx)) }
    var hsLimit by remember { mutableIntStateOf(OverlayPrefs.getHsLimit(ctx)) }
    var recoil by remember { mutableIntStateOf(OverlayPrefs.getRecoilStrength(ctx)) }
    val hsKey = remember { OverlayPrefs.getHsKey(ctx) }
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
                Text("Type numbers directly or slide • Bind keys in Floating Sensitivity", color = glass.textSecondary, fontSize = 11.sp)
            }
        }

        Spacer(Modifier.height(14.dp))

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Bolt, null, tint = glass.accent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("ULTRA SMOOTH MOUSE (0 - 200)", color = glass.accent, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                }
                Spacer(Modifier.height(8.dp))
                EditableSensSlider("Smoothness & Speed", smooth, 0, 200) {
                    smooth = it; OverlayPrefs.setSmoothSens(ctx, it)
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.GpsFixed, null, tint = glass.accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("AUTO HEADSHOT (AIM LOCK ONLY)", color = glass.accent, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    Text("Key: $hsKey", color = glass.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(8.dp))
                EditableSensSlider("Drag Speed (0-1500)", hsSpeed, 0, 1500) {
                    hsSpeed = it; OverlayPrefs.setHsSpeed(ctx, it)
                }
                EditableSensSlider("Drag Limit (0 = Unlimited • Max 1500)", hsLimit, 0, 1500) {
                    hsLimit = it; OverlayPrefs.setHsLimit(ctx, it)
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("RECOIL CONTROL (-100 TO +100)", color = glass.accent, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                    Text("Key: $recKey", color = glass.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(8.dp))
                EditableSensSlider("Auto Drag (- Down / + Up)", recoil, -100, 100) {
                    recoil = it; OverlayPrefs.setRecoilStrength(ctx, it)
                }
                TextButton(onClick = { recoil = 0; OverlayPrefs.setRecoilStrength(ctx, 0); Toast.makeText(ctx, "Recoil OFF (0)", Toast.LENGTH_SHORT).show() }) {
                    Text("RESET RECOIL TO 0 (OFF)", color = glass.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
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
