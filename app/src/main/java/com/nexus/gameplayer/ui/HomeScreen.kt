package com.nexus.gameplayer.ui

import android.content.pm.PackageManager
import androidx.compose.foundation.Image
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.nexus.gameplayer.data.DeviceMonitor
import com.nexus.gameplayer.data.SensitivityPrefs
import com.nexus.gameplayer.theme.*

data class GameItem(val name: String, val packageName: String)

@Composable
fun HomeScreen(
    games: List<GameItem>,
    isActivated: Boolean,
    onAddGameClick: () -> Unit,
    onDeleteGame: (GameItem) -> Unit,
    onPlayGame: (GameItem) -> Unit,
    onActivateClick: () -> Unit
) {
    val ctx = LocalContext.current
    val devInfo = remember { DeviceMonitor.scan(ctx) }
    val sensCfg = remember { SensitivityPrefs.load(ctx) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        // 1. Premium Branding Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Brush.linearGradient(listOf(ElectricBlue, NeonPurple))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.SportsEsports, null, tint = PremiumWhite, modifier = Modifier.size(26.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("NEXUS GAME PLAYER", color = PremiumWhite, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                    Text("PRO KEYMAPPER • DEX READY", color = GamingCyan, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
            Button(
                onClick = onActivateClick,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                colors = ButtonDefaults.buttonColors(containerColor = if (isActivated) GamingGreen else ElectricBlue)
            ) {
                Icon(Icons.Default.Bolt, null, tint = if (isActivated) Color.Black else PremiumWhite, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    if (isActivated) "ACTIVE" else "ACTIVATE",
                    color = if (isActivated) Color.Black else PremiumWhite,
                    fontSize = 11.sp, fontWeight = FontWeight.ExtraBold
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // 2. Hardware & Sensitivity Quick Status Card
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceCard),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, Brush.linearGradient(listOf(ElectricBlue.copy(alpha = 0.6f), NeonPurple.copy(alpha = 0.6f))), RoundedCornerShape(20.dp))
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    StatusChip(Icons.Default.Mouse, devInfo.mouseName?.take(14) ?: "No Mouse", devInfo.hasMouse)
                    StatusChip(Icons.Default.Keyboard, devInfo.keyboardName?.take(14) ?: "No Keyboard", devInfo.hasKeyboard)
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = Color(0xFF263052))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Tune, null, tint = GamingCyan, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("X: ${sensCfg.sensX}  •  Y: ${sensCfg.sensY}  •  Ptr: ${sensCfg.pointerSpeed}", color = PremiumWhite, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        if (sensCfg.smoothMovement) "SMOOTH ON" else "RAW",
                        color = if (sensCfg.smoothMovement) GamingGreen else Color(0xFF94A3B8),
                        fontSize = 10.sp, fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // 3. Large Add Game CTA
        Button(
            onClick = onAddGameClick,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(16.dp),
            contentPadding = PaddingValues(0.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.horizontalGradient(listOf(ElectricBlue, NeonPurple)), RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Add, null, tint = PremiumWhite, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("ADD GAME TO LIBRARY", color = PremiumWhite, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        // 4. My Games Section
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("MY GAMES (${games.size})", color = Color(0xFF94A3B8), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
            Text("Tap PLAY to launch", color = GamingCyan, fontSize = 11.sp)
        }
        Spacer(Modifier.height(10.dp))

        if (games.isEmpty()) {
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = SurfaceCard), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.SportsEsports, null, tint = Color(0xFF475569), modifier = Modifier.size(44.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("No games added yet", color = PremiumWhite, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text("Tap 'ADD GAME TO LIBRARY' to add Free Fire, BGMI, or any game.", color = Color(0xFF94A3B8), fontSize = 12.sp)
                }
            }
        } else {
            games.forEach { game ->
                GameRowCard(
                    game = game,
                    pm = ctx.packageManager,
                    onPlay = { onPlayGame(game) },
                    onDelete = { onDeleteGame(game) }
                )
                Spacer(Modifier.height(10.dp))
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun StatusChip(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, active: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) Color(0xFF132A24) else MidnightBg)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Icon(icon, null, tint = if (active) GamingGreen else Color(0xFF64748B), modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = if (active) PremiumWhite else Color(0xFF94A3B8), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun GameRowCard(game: GameItem, pm: PackageManager, onPlay: () -> Unit, onDelete: () -> Unit) {
    val iconBmp = remember(game.packageName) {
        runCatching { pm.getApplicationIcon(game.packageName).toBitmap(96, 96).asImageBitmap() }.getOrNull()
    }
    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = SurfaceCard), modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (iconBmp != null) {
                Image(bitmap = iconBmp, contentDescription = game.name, modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)))
            } else {
                Box(modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(ElectricBlue), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.SportsEsports, null, tint = PremiumWhite)
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(game.name, color = PremiumWhite, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(game.packageName, color = Color(0xFF94A3B8), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, null, tint = Color(0xFF64748B), modifier = Modifier.size(20.dp))
            }
            Button(
                onClick = onPlay,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = GamingGreen)
            ) {
                Icon(Icons.Default.PlayArrow, null, tint = Color.Black, modifier = Modifier.size(18.dp))
                Text("PLAY", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}
