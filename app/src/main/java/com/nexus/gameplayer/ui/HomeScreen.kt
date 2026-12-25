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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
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
    val isFire = glass.isFire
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
        // 1. Header Bar (Water Aqua / Fire Inferno)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (isFire) Brush.radialGradient(listOf(Color(0x66FF8A2B), Color(0x40541806)))
                            else Brush.radialGradient(listOf(Color(0x557CEBFF), Color(0x30145C84)))
                        )
                        .border(
                            1.4.dp,
                            if (isFire) Brush.linearGradient(listOf(Color(0xFF38D4FF), Color(0xFFFF8C2B)))
                            else Brush.linearGradient(listOf(Color(0xAA9CEBFF), Color(0xAA38D4FF))),
                            RoundedCornerShape(16.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (isFire) Icons.Default.LocalFireDepartment else Icons.Default.SportsEsports,
                        null,
                        tint = if (isFire) Color(0xFFFFB866) else Color(0xFFE0F7FF),
                        modifier = Modifier.size(25.dp)
                    )
                }
                Spacer(Modifier.width(11.dp))
                Column {
                    Text("Nexus Game Player", color = glass.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                    Text(
                        if (devInfo.connectionType != "None") "READY • ${devInfo.connectionType.uppercase()}"
                        else if (isFire) "WATER & FIRE EDITION • DEX READY"
                        else "CRYSTAL WATER ENGINE • DEX READY",
                        color = glass.accent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp
                    )
                }
            }

            Box(
                modifier = Modifier
                    .shadow(14.dp, RoundedCornerShape(50), ambientColor = glass.accent, spotColor = glass.accentDeep)
                    .clip(RoundedCornerShape(50))
                    .background(
                        when {
                            isActivated -> Brush.horizontalGradient(listOf(Color(0xFF0FD9A8), Color(0xFF00B8D4)))
                            isFire -> Brush.horizontalGradient(listOf(Color(0xFFFFA826), Color(0xFFFF4D00)))
                            else -> Brush.horizontalGradient(listOf(Color(0xFF2CE8FF), Color(0xFF1A78FF)))
                        }
                    )
                    .border(
                        1.2.dp,
                        if (isFire) Color(0xCCFFE0A3) else Color(0xCCB8F6FF),
                        RoundedCornerShape(50)
                    )
                    .clickable { onActivateClick() }
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (isRootMode && isActivated) Icons.Default.Shield else Icons.Default.Bolt,
                        null, tint = Color.White, modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        when {
                            isActivated && isRootMode -> "ROOT"
                            isActivated -> "ACTIVE"
                            else -> "ACTIVATE"
                        },
                        color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }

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
                        colors = ButtonDefaults.buttonColors(containerColor = glass.accentDeep)
                    ) {
                        Text("ROOT START", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // 2. Hardware & Status Capsule
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassDevicePill(Icons.Default.Mouse, devInfo.mouseName?.take(14) ?: "No Mouse", devInfo.hasMouse, Modifier.weight(1f))
                    GlassDevicePill(Icons.Default.Keyboard, devInfo.keyboardName?.take(14) ?: "No Keyboard", devInfo.hasKeyboard, Modifier.weight(1f))
                }
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 10.dp),
                    color = if (isFire) Color(0x33FF9642) else Color(0x2E8CEAFF)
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
                            "Smooth: ${com.nexus.gameplayer.service.OverlayPrefs.getSmoothSens(ctx)}  •  Rec Y:${com.nexus.gameplayer.service.OverlayPrefs.getRecoilStrength(ctx)} X:${com.nexus.gameplayer.service.OverlayPrefs.getRecoilX(ctx)}"Empty") "OFF" else it }}  •  Rec: ${com.nexus.gameplayer.service.OverlayPrefs.getRecoilStrength(ctx)}",
                            color = glass.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (sensCfg.smoothMovement) Brush.horizontalGradient(listOf(Color(0xFF17E6B6), Color(0xFF10A87A)))
                                else Brush.horizontalGradient(listOf(glass.chipBg, glass.chipBg))
                            )
                            .border(1.dp, Color(0x99A6FFF0), RoundedCornerShape(50))
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        Text(
                            if (sensCfg.smoothMovement) "SMOOTH ON" else "RAW",
                            color = if (sensCfg.smoothMovement) Color.White else glass.textSecondary,
                            fontSize = 10.sp, fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        // 3. Game Arena Header + Add Pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("GAME ARENA", color = glass.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.8.sp)
                Text(
                    if (games.isEmpty()) "Add your favorite games to begin"
                    else "${games.size} game${if (games.size > 1) "s" else ""} • Swipe to switch",
                    color = if (isFire) glass.accent else glass.textSecondary, fontSize = 11.sp
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (isFire) Brush.verticalGradient(listOf(Color(0x55FF7A24), Color(0x385C1C06)))
                        else Brush.verticalGradient(listOf(Color(0x4D7CEBFF), Color(0x281B6B93)))
                    )
                    .border(
                        1.2.dp,
                        if (isFire) Color(0xBBFFA95C) else Color(0x999CEBFF),
                        RoundedCornerShape(50)
                    )
                    .clickable { onAddGameClick() }
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Add, null, tint = glass.accent, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Game", color = glass.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // 4. Big Selected Game Hero Carousel
        if (games.isEmpty()) {
            GlassCard(modifier = Modifier.fillMaxWidth().clickable { onAddGameClick() }) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 38.dp, horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(86.dp)
                            .clip(RoundedCornerShape(28.dp))
                            .background(glass.accentSoft)
                            .border(1.4.dp, glass.glassBorder, RoundedCornerShape(28.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.AddCircleOutline, null, tint = glass.accent, modifier = Modifier.size(42.dp))
                    }
                    Spacer(Modifier.height(14.dp))
                    Text("Add Your First Game", color = glass.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Tap to pick Free Fire, BGMI, Minecraft, Among Us or any installed game",
                        color = glass.textSecondary, fontSize = 12.sp, textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            val pagerState = rememberPagerState(pageCount = { games.size })
            HorizontalPager(
                state = pagerState,
                contentPadding = PaddingValues(horizontal = if (games.size > 1) 18.dp else 0.dp),
                pageSpacing = 14.dp,
                modifier = Modifier.fillMaxWidth()
            ) { page ->
                val game = games[page]
                val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction).absoluteValue
                val scale = lerpF(0.92f, 1f, 1f - pageOffset.coerceIn(0f, 1f))
                val alpha = lerpF(0.68f, 1f, 1f - pageOffset.coerceIn(0f, 1f))

                BigGameHeroCard(
                    game = game,
                    isActivated = isActivated,
                    onPlay = { onPlayGame(game) },
                    onDelete = { onDeleteGame(game) },
                    modifier = Modifier.fillMaxWidth().graphicsLayer {
                        scaleX = scale; scaleY = scale; this.alpha = alpha
                    }
                )
            }

            // Quick Game Icon Switcher (Water bubble ring vs Blazing Fire square ring)
            if (games.size > 1) {
                Spacer(Modifier.height(16.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    itemsIndexed(games) { index, item ->
                        val selected = pagerState.currentPage == index
                        val bmp = remember(item.packageName) {
                            runCatching {
                                ctx.packageManager.getApplicationIcon(item.packageName).toBitmap(128, 128).asImageBitmap()
                            }.getOrNull()
                        }
                        val shape = if (selected && !isFire) CircleShape else RoundedCornerShape(18.dp)
                        Box(
                            modifier = Modifier
                                .size(if (selected) 62.dp else 52.dp)
                                .shadow(
                                    if (selected) 16.dp else 0.dp,
                                    shape,
                                    ambientColor = glass.accent,
                                    spotColor = glass.accentDeep
                                )
                                .clip(shape)
                                .background(
                                    when {
                                        selected && isFire -> Brush.radialGradient(listOf(Color(0x88FF9E2C), Color(0x55FF3D00)))
                                        selected -> Brush.radialGradient(listOf(Color(0x667CEBFF), Color(0x33166894)))
                                        isFire -> Brush.verticalGradient(listOf(Color(0x3D6E260C), Color(0x28290C04)))
                                        else -> Brush.verticalGradient(listOf(Color(0x3850A5CC), Color(0x220B2B42)))
                                    }
                                )
                                .border(
                                    width = if (selected) 2.3.dp else 1.dp,
                                    color = when {
                                        selected && isFire -> Color(0xFFFFC95C)
                                        selected -> Color(0xEE8CF2FF)
                                        else -> glass.glassBorder
                                    },
                                    shape = shape
                                )
                                .clickable { scope.launch { pagerState.animateScrollToPage(index) } }
                                .padding(if (selected) 7.dp else 5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (bmp != null) {
                                Image(bmp, item.name, modifier = Modifier.fillMaxSize().clip(if (selected && !isFire) CircleShape else RoundedCornerShape(12.dp)))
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
    val isFire = glass.isFire
    val iconBmp = remember(game.packageName) {
        runCatching {
            ctx.packageManager.getApplicationIcon(game.packageName).toBitmap(256, 256).asImageBitmap()
        }.getOrNull()
    }

    Box(
        modifier = modifier
            .shadow(22.dp, RoundedCornerShape(32.dp), ambientColor = glass.accent.copy(alpha = 0.30f), spotColor = glass.accentDeep.copy(alpha = 0.40f))
            .clip(RoundedCornerShape(32.dp))
            .background(
                if (isFire) Brush.verticalGradient(listOf(Color(0x669C3B0E), Color(0x47451506), Color(0x521F0803)))
                else Brush.verticalGradient(listOf(Color(0x5264C9F2), Color(0x301B5A7E), Color(0x3D0B2D47)))
            )
            .border(
                width = 1.6.dp,
                brush = if (isFire) Brush.linearGradient(listOf(Color(0xCCFFD07A), Color(0x70FF5700), Color(0xB8FF9E3B)))
                else Brush.linearGradient(listOf(Color(0xB8A6F4FF), Color(0x4545B8E6), Color(0x888AEBFF))),
                shape = RoundedCornerShape(32.dp)
            )
            .drawBehind {
                if (!isFire) {
                    val drops = listOf(
                        Triple(size.width * 0.12f, size.height * 0.14f, 12.dp.toPx()),
                        Triple(size.width * 0.06f, size.height * 0.25f, 5.dp.toPx()),
                        Triple(size.width * 0.90f, size.height * 0.68f, 6.dp.toPx())
                    )
                    drops.forEach { (x, y, r) ->
                        drawCircle(Color(0x389CF2FF), r, Offset(x, y))
                        drawCircle(Color(0xA6D2FAFF), r, Offset(x, y), style = Stroke(1.dp.toPx()))
                        drawCircle(Color.White.copy(alpha = 0.8f), r * 0.25f, Offset(x - r * 0.3f, y - r * 0.3f))
                    }
                } else {
                    // Fiery edge glow & floating embers inside card
                    drawCircle(
                        Brush.radialGradient(listOf(Color(0x55FF6A00), Color.Transparent), Offset(size.width * 0.12f, size.height * 0.15f), size.width * 0.42f),
                        size.width * 0.42f, Offset(size.width * 0.12f, size.height * 0.15f)
                    )
                    drawCircle(
                        Brush.radialGradient(listOf(Color(0x4DFF8C24), Color.Transparent), Offset(size.width * 0.88f, size.height * 0.80f), size.width * 0.40f),
                        size.width * 0.40f, Offset(size.width * 0.88f, size.height * 0.80f)
                    )
                    val sparks = listOf(
                        Triple(size.width * 0.14f, size.height * 0.22f, 4.dp.toPx()),
                        Triple(size.width * 0.82f, size.height * 0.30f, 3.dp.toPx()),
                        Triple(size.width * 0.18f, size.height * 0.65f, 3.5.dp.toPx()),
                        Triple(size.width * 0.88f, size.height * 0.58f, 4.5.dp.toPx())
                    )
                    sparks.forEach { (x, y, r) ->
                        drawCircle(Color(0x88FF7A1A), r * 2.2f, Offset(x, y))
                        drawCircle(Color(0xFFFFE58F), r * 0.7f, Offset(x, y))
                    }
                }
            }
    ) {
        IconButton(
            onClick = onDelete,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(12.dp)
                .size(38.dp)
                .clip(CircleShape)
                .background(if (isFire) Color(0x4D7A2208) else Color(0x4054B8E0))
                .border(1.dp, if (isFire) Color(0xBBFF8C42) else Color(0x999CEBFF), CircleShape)
        ) {
            Icon(Icons.Default.DeleteOutline, "Remove", tint = if (isFire) Color(0xFFFF7A45) else glass.accent, modifier = Modifier.size(19.dp))
        }

        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Game Icon Showcase Frame (Water Bubble Ring OR Water+Fire Fusion Ring)
            Box(
                modifier = Modifier
                    .size(128.dp)
                    .shadow(20.dp, RoundedCornerShape(36.dp), ambientColor = glass.accent, spotColor = glass.accentDeep)
                    .clip(RoundedCornerShape(36.dp))
                    .background(
                        if (isFire) Brush.sweepGradient(listOf(Color(0xAAFF9E2C), Color(0xAAFF3D00), Color(0x8820E3FF), Color(0xAAFF9E2C)))
                        else Brush.radialGradient(listOf(Color(0x669CF2FF), Color(0x33166791)))
                    )
                    .border(
                        2.4.dp,
                        if (isFire) Brush.linearGradient(listOf(Color(0xFF5EE8FF), Color(0xFFFFC95C), Color(0xFFFF5500)))
                        else Brush.linearGradient(listOf(Color(0xCCAEF6FF), Color(0xCC5CE0FF))),
                        RoundedCornerShape(36.dp)
                    )
                    .padding(10.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(26.dp))
                        .border(1.5.dp, if (isFire) Color(0xCCFFE5A3) else Color(0xB3D4FBFF), RoundedCornerShape(26.dp))
                ) {
                    if (iconBmp != null) {
                        Image(iconBmp, game.name, modifier = Modifier.fillMaxSize())
                    } else {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.SportsEsports, null, tint = glass.accent, modifier = Modifier.size(54.dp))
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Text(game.name, color = glass.textPrimary, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(3.dp))
            Text(game.packageName, color = glass.textSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)

            Spacer(Modifier.height(20.dp))

            // Play Button (Water Aqua Gradient vs Blazing Fire Gradient)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .shadow(18.dp, RoundedCornerShape(22.dp), ambientColor = glass.accent, spotColor = glass.accentDeep)
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        if (isFire) Brush.horizontalGradient(listOf(Color(0xFFFF4D00), Color(0xFFFF7A00), Color(0xFFFFB020)))
                        else Brush.horizontalGradient(listOf(Color(0xFF28EAFF), Color(0xFF199BFF), Color(0xFF1E6BFF)))
                    )
                    .border(
                        1.4.dp,
                        if (isFire) Color(0xCCFFE29A) else Color(0xCCB8F6FF),
                        RoundedCornerShape(22.dp)
                    )
                    .clickable { onPlay() },
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.PlayArrow, null, tint = Color.White, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (isActivated) "LAUNCH GAME" else "ACTIVATE & PLAY",
                        color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.7.sp
                    )
                }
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
                12.dp,
                RoundedCornerShape(24.dp),
                ambientColor = if (glass.isFire) Color(0x44FF5500) else Color(0x3300C6FF),
                spotColor = Color(0x45000000)
            )
            .clip(RoundedCornerShape(24.dp))
            .background(
                if (glass.isFire) Brush.verticalGradient(listOf(Color(0x4D7A2A0C), Color(0x38290C04)))
                else Brush.verticalGradient(listOf(Color(0x4466CCF2), Color(0x29134668)))
            )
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
            .clip(RoundedCornerShape(50))
            .background(
                when {
                    connected -> Brush.horizontalGradient(listOf(Color(0x3818E6B3), Color(0x2820E3FF)))
                    glass.isFire -> Brush.horizontalGradient(listOf(Color(0x40541B08), Color(0x2E240A03)))
                    else -> Brush.horizontalGradient(listOf(Color(0x334098BF), Color(0x220D334D)))
                }
            )
            .border(
                1.dp,
                if (connected) glass.success.copy(alpha = 0.75f) else glass.glassBorder.copy(alpha = 0.75f),
                RoundedCornerShape(50)
            )
            .padding(horizontal = 11.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = if (connected) glass.success else if (glass.isFire) glass.accent else glass.textSecondary, modifier = Modifier.size(17.dp))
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
                .size(8.dp)
                .clip(CircleShape)
                .background(if (connected) glass.success else if (glass.isFire) Color(0xFFFF4D38) else glass.accent)
        )
    }
}
