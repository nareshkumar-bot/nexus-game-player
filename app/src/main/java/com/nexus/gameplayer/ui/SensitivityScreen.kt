package com.nexus.gameplayer.ui

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexus.gameplayer.data.SensitivityConfig
import com.nexus.gameplayer.data.SensitivityPrefs
import com.nexus.gameplayer.theme.*
import kotlin.math.hypot

@Composable
fun SensitivityScreen() {
    val ctx = LocalContext.current
    var cfg by remember { mutableStateOf(SensitivityPrefs.load(ctx)) }
    var dotX by remember { mutableFloatStateOf(0.5f) }
    var dotY by remember { mutableFloatStateOf(0.5f) }

    fun update(newCfg: SensitivityConfig) {
        cfg = newCfg
        SensitivityPrefs.save(ctx, newCfg)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Tune, null, tint = GamingCyan, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("SENSITIVITY ENGINE", color = PremiumWhite, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
                Text("DPI-Normalized • Instant Persistence", color = Color(0xFF94A3B8), fontSize = 11.sp)
            }
            OutlinedButton(
                onClick = {
                    cfg = SensitivityPrefs.reset(ctx)
                    dotX = 0.5f; dotY = 0.5f
                    Toast.makeText(ctx, "Reset to Default", Toast.LENGTH_SHORT).show()
                },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(Icons.Default.Refresh, null, tint = GamingCyan, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("RESET", color = GamingCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(Modifier.height(14.dp))

        // Live Sensitivity Preview Pad
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceCard),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.5.dp, Brush.linearGradient(listOf(ElectricBlue, NeonPurple)), RoundedCornerShape(20.dp))
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text("LIVE SENSITIVITY TEST PAD (DRAG TO TEST)", color = GamingCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MidnightBg)
                        .pointerInput(cfg) {
                            detectDragGestures { change, drag ->
                                change.consume()
                                val mag = hypot(drag.x.toDouble(), drag.y.toDouble()).toFloat()
                                val accel = if (cfg.accelerationEnabled && mag > 4f) {
                                    (1f + ((mag - 4f) / 35f) * (cfg.accelerationCurve - 1f)).coerceIn(1f, 2.5f)
                                } else 1f
                                val sx = (drag.x * (cfg.sensX / 100f) * accel) / size.width.coerceAtLeast(1)
                                val sy = (drag.y * (cfg.sensY / 100f) * accel) / size.height.coerceAtLeast(1)
                                dotX = (dotX + sx).coerceIn(0.05f, 0.95f)
                                dotY = (dotY + sy).coerceIn(0.08f, 0.92f)
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cx = size.width * dotX
                        val cy = size.height * dotY
                        drawLine(Color(0x3320D9FF), Offset(cx, 0f), Offset(cx, size.height), strokeWidth = 2f)
                        drawLine(Color(0x3320D9FF), Offset(0f, cy), Offset(size.width, cy), strokeWidth = 2f)
                        drawCircle(GamingCyan, radius = 14f, center = Offset(cx, cy))
                        drawCircle(PremiumWhite, radius = 5f, center = Offset(cx, cy))
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // Sliders Card
        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = SurfaceCard), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                SensSlider("X-Axis Sensitivity (Horizontal)", cfg.sensX, 1..200, GamingCyan) { update(cfg.copy(sensX = it)) }
                Spacer(Modifier.height(8.dp))
                SensSlider("Y-Axis Sensitivity (Vertical / Headshot)", cfg.sensY, 1..200, NeonPurple) { update(cfg.copy(sensY = it)) }
                Spacer(Modifier.height(8.dp))
                SensSlider("Pointer Speed (Unlocked Cursor)", cfg.pointerSpeed, 1..100, GamingGreen) { update(cfg.copy(pointerSpeed = it)) }
            }
        }

        Spacer(Modifier.height(14.dp))

        // Toggles Card
        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = SurfaceCard), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Smooth Movement", color = PremiumWhite, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text("VSync glide filter to remove micro-jitter", color = Color(0xFF94A3B8), fontSize = 11.sp)
                    }
                    Switch(checked = cfg.smoothMovement, onCheckedChange = { update(cfg.copy(smoothMovement = it)) })
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = Color(0xFF263052))
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Pointer Acceleration", color = PremiumWhite, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text("Boost fast flicks while keeping slow aim steady", color = Color(0xFF94A3B8), fontSize = 11.sp)
                    }
                    Switch(checked = cfg.accelerationEnabled, onCheckedChange = { update(cfg.copy(accelerationEnabled = it)) })
                }
                if (cfg.accelerationEnabled) {
                    Spacer(Modifier.height(8.dp))
                    Text("Acceleration Curve: ${"%.2f".format(cfg.accelerationCurve)}x", color = GamingCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Slider(
                        value = cfg.accelerationCurve,
                        onValueChange = { update(cfg.copy(accelerationCurve = it)) },
                        valueRange = 1.0f..2.5f
                    )
                }
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun SensSlider(label: String, value: Int, range: IntRange, accent: Color, onValue: (Int) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = PremiumWhite, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Text("$value", color = accent, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
    }
    Slider(
        value = value.toFloat(),
        onValueChange = { onValue(it.toInt()) },
        valueRange = range.first.toFloat()..range.last.toFloat(),
        colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
    )
}
