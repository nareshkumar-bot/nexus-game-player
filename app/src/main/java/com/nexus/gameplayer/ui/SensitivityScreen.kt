package com.nexus.gameplayer.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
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
                Text("SENSITIVITY ENGINE", color = glass.textPrimary, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
                Text("Bind trigger keys inside game via Floating Sensitivity icon", color = glass.textSecondary, fontSize = 11.sp)
            }
        }

        Spacer(Modifier.height(14.dp))

        // 1. Ultra Smooth Mouse
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Bolt, null, tint = glass.accent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("ULTRA SMOOTH MOUSE (0 - 100)", color = glass.accent, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Smoothness & Speed Boost", color = glass.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text("$smooth / 100", color = glass.accent, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                }
                Slider(
                    value = smooth.toFloat(),
                    onValueChange = { smooth = it.roundToInt(); OverlayPrefs.setSmoothSens(ctx, smooth) },
                    valueRange = 0f..100f,
                    colors = SliderDefaults.colors(thumbColor = glass.accent, activeTrackColor = glass.accent)
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // 2. Auto Headshot
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.GpsFixed, null, tint = glass.accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("AUTO HEADSHOT", color = glass.accent, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    Text("Key: $hsKey", color = glass.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Drag Speed", color = glass.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text(if (hsSpeed == 0) "OFF" else "$hsSpeed / 500", color = glass.accent, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                }
                Slider(
                    value = hsSpeed.toFloat(),
                    onValueChange = { hsSpeed = it.roundToInt(); OverlayPrefs.setHsSpeed(ctx, hsSpeed) },
                    valueRange = 0f..500f,
                    colors = SliderDefaults.colors(thumbColor = glass.accent, activeTrackColor = glass.accent)
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Drag Limit (Height)", color = glass.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text(if (hsLimit == 0) "OFF" else "$hsLimit / 500", color = glass.accent, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                }
                Slider(
                    value = hsLimit.toFloat(),
                    onValueChange = { hsLimit = it.roundToInt(); OverlayPrefs.setHsLimit(ctx, hsLimit) },
                    valueRange = 0f..500f,
                    colors = SliderDefaults.colors(thumbColor = glass.accent, activeTrackColor = glass.accent)
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // 3. Recoil Control (-100..+100)
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("RECOIL CONTROL (-100 TO +100)", color = glass.accent, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                    Text("Key: $recKey", color = glass.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Auto Drag Strength", color = glass.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text(
                        when {
                            recoil == 0 -> "0 (OFF)"
                            recoil > 0 -> "+$recoil (UP)"
                            else -> "$recoil (DOWN)"
                        },
                        color = glass.accent, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold
                    )
                }
                Slider(
                    value = recoil.toFloat(),
                    onValueChange = { recoil = it.roundToInt(); OverlayPrefs.setRecoilStrength(ctx, recoil) },
                    valueRange = -100f..100f,
                    colors = SliderDefaults.colors(thumbColor = glass.accent, activeTrackColor = glass.accent)
                )
                TextButton(onClick = { recoil = 0; OverlayPrefs.setRecoilStrength(ctx, 0); Toast.makeText(ctx, "Recoil set to 0 (OFF)", Toast.LENGTH_SHORT).show() }) {
                    Text("RESET RECOIL TO 0 (OFF)", color = glass.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
