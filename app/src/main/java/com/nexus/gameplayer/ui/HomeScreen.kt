package com.nexus.gameplayer.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class GameItem(val name: String, val packageName: String)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    games: List<GameItem>,
    isDarkTheme: Boolean,
    isActivated: Boolean,
    onToggleTheme: () -> Unit,
    onAddGameClick: () -> Unit,
    onPlayGame: (GameItem) -> Unit,
    onActivateClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val pagerState = rememberPagerState(pageCount = { games.size.coerceAtLeast(1) })

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("NEXUS GAME PLAYER", color = colors.onBackground, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                Text("GAMING CONTROL CENTER", color = colors.primary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            IconButton(onClick = onToggleTheme) {
                Icon(
                    imageVector = if (isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                    contentDescription = "Toggle Theme",
                    tint = colors.primary
                )
            }
        }

        Spacer(Modifier.height(16.dp))
        Text("MY GAMES", color = colors.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))

        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 36.dp),
            pageSpacing = 14.dp,
            modifier = Modifier.fillMaxWidth().height(210.dp)
        ) { page ->
            val game = games.getOrNull(page)
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = colors.surface),
                border = BorderStroke(1.5.dp, colors.primary.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxSize()
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Default.SportsEsports, null, tint = colors.primary, modifier = Modifier.size(64.dp))
                    Text(game?.name ?: "No Games Added", color = colors.onSurface, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Button(
                        onClick = { if (game != null) onPlayGame(game) else onAddGameClick() },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.primary),
                        modifier = Modifier.fillMaxWidth(0.7f)
                    ) {
                        Icon(Icons.Default.PlayArrow, null)
                        Spacer(Modifier.width(4.dp))
                        Text(if (game != null) "PLAY" else "ADD NOW", fontWeight = FontWeight.Bold)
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

        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = colors.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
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
                Button(
                    onClick = onActivateClick,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.primary)
                ) {
                    Text(if (isActivated) "READY" else "ACTIVATE", fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            DeviceMiniCard("KEYBOARD", "Not Connected", Icons.Default.Keyboard, Modifier.weight(1f))
            DeviceMiniCard("MOUSE", "Not Connected", Icons.Default.Mouse, Modifier.weight(1f))
        }
    }
}

@Composable
private fun DeviceMiniCard(title: String, status: String, icon: ImageVector, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surface),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Icon(icon, null, tint = colors.primary, modifier = Modifier.size(28.dp))
            Spacer(Modifier.height(8.dp))
            Text(title, color = colors.onSurface, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(status, color = colors.onSurfaceVariant, fontSize = 12.sp)
        }
    }
}
