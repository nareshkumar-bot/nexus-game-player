package com.nexus.gameplayer.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.nexus.gameplayer.adb.RootActivator
import com.nexus.gameplayer.data.DeviceMonitor
import com.nexus.gameplayer.data.SensitivityPrefs
import com.nexus.gameplayer.theme.LocalNexusGlass
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

data class GameItem(val name: String, val packageName: String)

private fun lerpF(start: Float, stop: Float, fraction: Float): Float =
    start + (stop - start) * fraction.coerceIn(0f, 1f)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    games: List<GameItem>,
    isActivated: Boolean,
    isRootMode: Boolean = false,
    onAddGameClick: () -> Unit,
    onDeleteGame: (GameItem) -> Unit,
    onPlayGame: (GameItem) -> Unit,
    onActivateClick: () -> Unit,
    onRootActivateClick: () -> Unit = {}
) {
    val ctx = LocalContext.current
    val glass = LocalNexusGlass.current
    val devInfo = DeviceMonitor.rememberLive(ctx)
    val sensCfg = remember(games.size, isActivated) { SensitivityPrefs.load(ctx) }
    val hasSu = remember { RootActivator.hasSuBinary() }
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .padding(bottom = 96.dp)
    ) {
        // 1. HarmonyOS Glass Header Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .shadow(10.dp, RoundedCornerShape(16.dp), ambientColor = glass.accent, spotColor = glass.accent)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Brush.linearGradient(listOf(glass.accent, Color(0xFFFF9F5A)))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.SportsEsports, null, tint = Color.White, modifier = Modifier.size(26.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        "Nexus Game Player",
                        color = glass.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        if (devInfo.connectionType != "None") "READY • ${devInfo.connectionType.uppercase()}"
                        else "CRYSTAL ENGINE • DEX READY",
                        color = glass.accent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp
                    )
                }
            }

            Surface(
                onClick = onActivateClick,
                shape = RoundedCornerShape(50),
                color = if (isActivated) glass.success.copy(alpha = 0.18f) else glass.accent,
                border = BorderStroke(
                    1.dp,
                    if (isActivated) glass.success.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.4f)
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        if (isRootMode && isActivated) Icons.Default.Shield else Icons.Default.Bolt,
                        null,
                        tint = if (isActivated) glass.success else Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        when {
                            isActivated && isRootMode -> "ROOT"
                            isActivated -> "ACTIVE"
                            else -> "ACTIVATE"
                        },
                        color = if (isActivated) glass.success else Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }

        // Quick 1-Tap Root Banner (only shown if su binary detected & not yet active)
        if (!isActivated && hasSu) {
            Spacer(Modifier.height(10.dp))
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Shield, null, tint = glass.accent, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text("Root Detected", color = glass.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text("1-tap instant engine without ADB", color = glass.textSecondary, fontSize = 11.sp)
                        }
                    }
                    Button(
                        onClick = onRootActivateClick,
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = glass.accent)
                    ) {
                        Text("ROOT START", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // 2. Live Hardware & Sensitivity Crystal Glass Capsule
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GlassDevicePill(
                        icon = Icons.Default.Mouse,
                        label = devInfo.mouseName?.take(14) ?: "No Mouse",
                        connected = devInfo.hasMouse,
                        modifier = Modifier.weight(1f)
                    )
                    GlassDevicePill(
                        icon = Icons.Default.Keyboard,
                        label = devInfo.keyboardName?.take(14) ?: "No Keyboard",
                        connected = devInfo.hasKeyboard,
                        modifier = Modifier.weight(1f)
                    )
                }
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 10.dp),
                    color = glass.textSecondary.copy(alpha = 0.14f)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Tune, null, tint = glass.accent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "X: ${sensCfg.sensX}  •  Y: ${sensCfg.sensY}  •  Ptr: ${sensCfg.pointerSpeed}",
                            color = glass.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (sensCfg.smoothMovement) glass.success.copy(alpha = 0.16f) else glass.chipBg
                    ) {
                        Text(
                            if (sensCfg.smoothMovement) "SMOOTH ON" else "RAW",
                            color = if (sensCfg.smoothMovement) glass.success else glass.textSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        // 3. Selected Game Showcase Header + Add Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    "GAME ARENA",
                    color = glass.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.8.sp
                )
                Text(
                    if (games.isEmpty()) "Add your favorite games to begin"
                    else "${games.size} game${if (games.size > 1) "s" else ""} • Swipe to switch",
                    color = glass.textSecondary,
                    fontSize = 11.sp
                )
            }
            FilledTonalButton(
                onClick = onAddGameClick,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = glass.accentSoft,
                    contentColor = glass.accent
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add Game", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(Modifier.height(14.dp))

        // 4. Big Selected Game Hero Carousel (HarmonyOS Crystal Window)
        if (games.isEmpty()) {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onAddGameClick() }
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 38.dp, horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(86.dp)
                            .clip(RoundedCornerShape(28.dp))
                            .background(glass.accentSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.AddCircleOutline, null, tint = glass.accent, modifier = Modifier.size(42.dp))
                    }
                    Spacer(Modifier.height(14.dp))
                    Text("Add Your First Game", color = glass.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Tap here to pick Free Fire, BGMI, Minecraft, Among Us or any installed game",
                        color = glass.textSecondary,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            val pagerState = rememberPagerState(pageCount = { games.size })
            HorizontalPager(
                state = pagerState,
                contentPadding = PaddingValues(horizontal = if (games.size > 1) 24.dp else 0.dp),
                pageSpacing = 14.dp,
                modifier = Modifier.fillMaxWidth()
            ) { page ->
                val game = games[page]
                val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction).absoluteValue
                val scale = lerpF(0.92f, 1f, 1f - pageOffset.coerceIn(0f, 1f))
                val alpha = lerpF(0.65f, 1f, 1f - pageOffset.coerceIn(0f, 1f))

                BigGameHeroCard(
                    game = game,
                    isActivated = isActivated,
                    onPlay = { onPlayGame(game) },
                    onDelete = { onDeleteGame(game) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            this.alpha = alpha
                        }
                )
            }

            // Quick Game Icon Switcher Dock
            if (games.size > 1) {
                Spacer(Modifier.height(16.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    itemsIndexed(games) { index, item ->
                        val selected = pagerState.currentPage == index
                        val bmp = remember(item.packageName) {
                            runCatching {
                                ctx.packageManager.getApplicationIcon(item.packageName).toBitmap(120, 120).asImageBitmap()
                            }.getOrNull()
                        }
                        Box(
                            modifier = Modifier
                                .size(if (selected) 58.dp else 50.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(glass.glassElevated)
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) glass.accent else glass.glassBorder,
                                    shape = RoundedCornerShape(18.dp)
                                )
                                .clickable { scope.launch { pagerState.animateScrollToPage(index) } }
                                .padding(5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (bmp != null) {
                                Image(bmp, item.name, modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(13.dp)))
                            } else {
                                Icon(Icons.Default.SportsEsports, null, tint = glass.accent)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BigGameHeroCard(
    game: GameItem,
    isActivated: Boolean,
    onPlay: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ctx = LocalContext.current
    val glass = LocalNexusGlass.current
    val iconBmp = remember(game.packageName) {
        runCatching {
            ctx.packageManager.getApplicationIcon(game.packageName).toBitmap(256, 256).asImageBitmap()
        }.getOrNull()
    }

    Box(
        modifier = modifier
            .shadow(
                elevation = if (glass.isDark) 18.dp else 14.dp,
                shape = RoundedCornerShape(30.dp),
                ambientColor = glass.accent.copy(alpha = 0.25f),
                spotColor = glass.accent.copy(alpha = 0.30f)
            )
            .clip(RoundedCornerShape(30.dp))
            .background(
                Brush.verticalGradient(
                    listOf(
                        glass.glassElevated,
                        glass.glassSurface,
                        glass.accentSoft
                    )
                )
            )
            .border(
                width = 1.4.dp,
                brush = Brush.linearGradient(
                    listOf(glass.glassBorder, glass.accent.copy(alpha = 0.45f), glass.glassBorder)
                ),
                shape = RoundedCornerShape(30.dp)
            )
    ) {
        // Delete button top-right
        IconButton(
            onClick = onDelete,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp)
                .size(34.dp)
                .clip(CircleShape)
                .background(glass.chipBg)
        ) {
            Icon(Icons.Default.DeleteOutline, "Remove", tint = glass.textSecondary, modifier = Modifier.size(18.dp))
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Big Glowing Squircle Game Icon
            Box(
                modifier = Modifier
                    .size(116.dp)
                    .shadow(16.dp, RoundedCornerShape(32.dp), ambientColor = glass.accent, spotColor = glass.accent)
                    .clip(RoundedCornerShape(32.dp))
                    .background(glass.glassElevated)
                    .border(2.dp, Color.White.copy(alpha = 0.75f), RoundedCornerShape(32.dp))
                    .padding(6.dp),
                contentAlignment = Alignment.Center
            ) {
                if (iconBmp != null) {
                    Image(
                        bitmap = iconBmp,
                        contentDescription = game.name,
                        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(26.dp))
                    )
                } else {
                    Icon(Icons.Default.SportsEsports, null, tint = glass.accent, modifier = Modifier.size(54.dp))
                }
            }

            Spacer(Modifier.height(16.dp))

            Text(
                game.name,
                color = glass.textPrimary,
                fontSize = 21.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(3.dp))
            Text(
                game.packageName,
                color = glass.textSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(Modifier.height(18.dp))

            Button(
                onClick = onPlay,
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(containerColor = glass.accent),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 8.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Icon(Icons.Default.PlayArrow, null, tint = Color.White, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    if (isActivated) "LAUNCH GAME" else "ACTIVATE & PLAY",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.6.sp
                )
            }
        }
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val glass = LocalNexusGlass.current
    Box(
        modifier = modifier
            .shadow(
                elevation = if (glass.isDark) 10.dp else 8.dp,
                shape = RoundedCornerShape(24.dp),
                ambientColor = Color.Black.copy(alpha = 0.08f),
                spotColor = Color.Black.copy(alpha = 0.10f)
            )
            .clip(RoundedCornerShape(24.dp))
            .background(glass.glassSurface)
            .border(1.2.dp, glass.glassBorder, RoundedCornerShape(24.dp)),
        content = content
    )
}

@Composable
private fun GlassDevicePill(
    icon: ImageVector,
    label: String,
    connected: Boolean,
    modifier: Modifier = Modifier
) {
    val glass = LocalNexusGlass.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (connected) glass.success.copy(alpha = 0.14f) else glass.chipBg)
            .border(
                1.dp,
                if (connected) glass.success.copy(alpha = 0.45f) else glass.glassBorder.copy(alpha = 0.5f),
                RoundedCornerShape(16.dp)
            )
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            null,
            tint = if (connected) glass.success else glass.textSecondary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(7.dp))
        Text(
            label,
            color = if (connected) glass.textPrimary else glass.textSecondary,
            fontSize = 12.sp,
            fontWeight = if (connected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(if (connected) glass.success else glass.textSecondary.copy(alpha = 0.35f))
        )
    }
}
