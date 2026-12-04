package com.nexus.gameplayer.ui

import android.content.Context
import android.hardware.input.InputManager
import android.view.InputDevice
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.absoluteValue

data class GameItem(val name: String, val packageName: String)

private fun detectHardware(): Pair<String?, String?> {
    var kb: String? = null
    var mouse: String? = null
    for (id in InputDevice.getDeviceIds()) {
        val dev = InputDevice.getDevice(id) ?: continue
        if (dev.isVirtual) continue
        val src = dev.sources
        if ((src and InputDevice.SOURCE_KEYBOARD) == InputDevice.SOURCE_KEYBOARD &&
            dev.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC
        ) {
            kb = dev.name
        }
        if ((src and InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE) {
            mouse = dev.name
        }
    }
    return kb to mouse
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    games: List<GameItem>,
    isActivated: Boolean,
    onAddGameClick: () -> Unit,
    onPlayGame: (GameItem) -> Unit,
    onDeleteGame: (GameItem) -> Unit,
    onActivateClick: () -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val pagerState = rememberPagerState(pageCount = { games.size.coerceAtLeast(1) })
    var hwState by remember { mutableStateOf(detectHardware()) }

    DisposableEffect(context) {
        val im = context.getSystemService(Context.INPUT_SERVICE) as InputManager
        val listener = object : InputManager.InputDeviceListener {
            override fun onInputDeviceAdded(deviceId: Int) { hwState = detectHardware() }
            override fun onInputDeviceRemoved(deviceId: Int) { hwState = detectHardware() }
            override fun onInputDeviceChanged(deviceId: Int) { hwState = detectHardware() }
        }
        im.registerInputDeviceListener(listener, null)
        onDispose { im.unregisterInputDeviceListener(listener) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Column {
            Text("NEXUS GAME PLAYER", color = colors.onBackground, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            Text("GAMING CONTROL CENTER", color = colors.primary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }

        Spacer(Modifier.height(16.dp))
        Text("MY GAMES", color = colors.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))

        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 56.dp),
            pageSpacing = 12.dp,
            modifier = Modifier.fillMaxWidth().height(220.dp)
        ) { page ->
            val game = games.getOrNull(page)
            val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction).absoluteValue.coerceIn(0f, 1f)
            val scale = 1f - (0.16f * pageOffset)
            val alpha = 1f - (0.35f * pageOffset)

            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = colors.surface),
                border = BorderStroke(1.5.dp, colors.primary.copy(alpha = if (pageOffset < 0.5f) 0.9f else 0.3f)),
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { scaleX = scale; scaleY = scale; this.alpha = alpha }
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (game != null) {
                        IconButton(
                            onClick = { onDeleteGame(game) },
                            modifier = Modifier.align(Alignment.TopEnd).padding(4.dp)
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove Game", tint = Color(0xFFEF4444), modifier = Modifier.size(20.dp))
                        }
                    }
                    Column(
                        modifier = Modifier.fillMaxSize().padding(16.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val icon = game?.let { rememberAppIcon(context, it.packageName) }
                        if (icon != null) {
                            Image(bitmap = icon, contentDescription = game.name, modifier = Modifier.size(76.dp).clip(RoundedCornerShape(18.dp)))
                        } else {
                            Icon(Icons.Default.SportsEsports, null, tint = colors.primary, modifier = Modifier.size(68.dp))
                        }
                        Text(
                            text = game?.name ?: "No Games Added",
                            color = colors.onSurface,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Button(
                            onClick = { if (game != null) onPlayGame(game) else onAddGameClick() },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.primary),
                            modifier = Modifier.fillMaxWidth(0.75f)
                        ) {
                            Icon(Icons.Default.PlayArrow, null)
                            Spacer(Modifier.width(4.dp))
                            Text(if (game != null) "PLAY" else "ADD NOW", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        OutlinedButton(
            onClick = onAddGameClick,
            shape = RoundedCornerShape(50),
            border = BorderStroke(1.5.dp, colors.primary),
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) {
            Icon(Icons.Default.Add, null, tint = colors.primary)
            Spacer(Modifier.width(6.dp))
            Text("ADD GAME", color = colors.primary, fontWeight = FontWeight.Bold)
        }

        Spacer(Modifier.height(16.dp))

        Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = colors.surface), modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("STATUS", color = colors.onSurfaceVariant, fontSize = 11.sp)
                    Text(
                        text = if (isActivated) "Activated" else "Not Activated",
                        color = if (isActivated) Color(0xFF22C55E) else colors.onSurface,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text("Inbuilt Wireless Debugging", color = colors.onSurfaceVariant, fontSize = 11.sp)
                }
                Button(onClick = onActivateClick, shape = RoundedCornerShape(10.dp), colors = ButtonDefaults.buttonColors(containerColor = colors.primary)) {
                    Text(if (isActivated) "READY" else "ACTIVATE", fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            DeviceMiniCard("KEYBOARD", hwState.first ?: "Not Connected", hwState.first != null, Icons.Default.Keyboard, Modifier.weight(1f))
            DeviceMiniCard("MOUSE", hwState.second ?: "Not Connected", hwState.second != null, Icons.Default.Mouse, Modifier.weight(1f))
        }
    }
}

@Composable
private fun DeviceMiniCard(title: String, status: String, connected: Boolean, icon: ImageVector, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = colors.surface), modifier = modifier) {
        Column(modifier = Modifier.padding(14.dp)) {
            Icon(icon, null, tint = if (connected) Color(0xFF22C55E) else colors.primary, modifier = Modifier.size(28.dp))
            Spacer(Modifier.height(8.dp))
            Text(title, color = colors.onSurface, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(
                text = status,
                color = if (connected) Color(0xFF22C55E) else colors.onSurfaceVariant,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
