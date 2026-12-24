package com.nexus.gameplayer

import android.Manifest
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexus.gameplayer.adb.AdbState
import com.nexus.gameplayer.adb.InputInjector
import com.nexus.gameplayer.adb.RootActivator
import com.nexus.gameplayer.data.GameStorage
import com.nexus.gameplayer.service.FloatingOverlayService
import com.nexus.gameplayer.theme.LocalNexusGlass
import com.nexus.gameplayer.theme.NexusTheme
import com.nexus.gameplayer.ui.*
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private fun hasUsageAccess(): Boolean {
        val appOps = getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), packageName)
        return mode == AppOpsManager.MODE_ALLOWED
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val crashFile = java.io.File(filesDir, "last_crash.txt")
        val prevHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            runCatching { crashFile.writeText(android.util.Log.getStackTraceString(e)) }
            prevHandler?.uncaughtException(t, e)
        }
        if (crashFile.exists()) {
            val trace = crashFile.readText().take(2500)
            android.app.AlertDialog.Builder(this)
                .setTitle("Nexus Crash Log")
                .setMessage(trace)
                .setPositiveButton("COPY") { _, _ ->
                    val cm = getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("NexusCrash", trace))
                    Toast.makeText(this, "Crash log copied!", Toast.LENGTH_SHORT).show()
                    crashFile.delete()
                }
                .setNegativeButton("CLEAR") { _, _ -> crashFile.delete() }
                .show()
        }
        if (Settings.canDrawOverlays(this) && hasUsageAccess()) {
            startForegroundService(Intent(this, FloatingOverlayService::class.java))
        }
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 100)
        }

        setContent {
            val themePrefs = remember { getSharedPreferences("nexus_settings", Context.MODE_PRIVATE) }
            var isFireMode by remember { mutableStateOf(themePrefs.getBoolean("fire_mode", false)) }
            var selectedTab by remember { mutableIntStateOf(0) }
            var lastBackMs by remember { mutableLongStateOf(0L) }
            var isActivatedState by remember { mutableStateOf(AdbState.isActivated || InputInjector.daemonReady) }
            var isRootState by remember { mutableStateOf(RootActivator.isRootMode) }

            LaunchedEffect(Unit) {
                InputInjector.attachAdb(this@MainActivity) { ok ->
                    if (ok) isActivatedState = true
                }
                while (true) {
                    isActivatedState = AdbState.isActivated || InputInjector.daemonReady
                    isRootState = RootActivator.isRootMode
                    delay(1200L)
                }
            }

            BackHandler {
                if (selectedTab != 0) selectedTab = 0
                else {
                    val now = System.currentTimeMillis()
                    if (now - lastBackMs < 2000L) finish()
                    else {
                        lastBackMs = now
                        Toast.makeText(this@MainActivity, "Press back again to exit Nexus", Toast.LENGTH_SHORT).show()
                    }
                }
            }

            var showPicker by remember { mutableStateOf(false) }
            var showActivation by remember { mutableStateOf(false) }
            val games = remember { mutableStateListOf<GameItem>().apply { addAll(GameStorage.loadGames(this@MainActivity)) } }
            val installedApps = remember { GameStorage.getInstalledApps(this@MainActivity) }

            NexusTheme(fireMode = isFireMode) {
                val glass = LocalNexusGlass.current
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(glass.bgTop, glass.bgMid, glass.bgBottom)))
                ) {
                    WaterBubbleBackground(modifier = Modifier.fillMaxSize())
                    Box(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        when (selectedTab) {
                            0 -> HomeScreen(
                                games = games,
                                isActivated = isActivatedState,
                                isRootMode = isRootState,
                                onAddGameClick = { showPicker = true },
                                onDeleteGame = { game ->
                                    games.remove(game)
                                    GameStorage.saveGames(this@MainActivity, games)
                                    Toast.makeText(this@MainActivity, "${game.name} removed", Toast.LENGTH_SHORT).show()
                                },
                                onPlayGame = { game ->
                                    if (!AdbState.isActivated && !InputInjector.daemonReady) {
                                        Toast.makeText(this@MainActivity, "Please activate Engine (Root or ADB) first!", Toast.LENGTH_SHORT).show()
                                        showActivation = true
                                        return@HomeScreen
                                    }
                                    if (!Settings.canDrawOverlays(this@MainActivity)) {
                                        Toast.makeText(this@MainActivity, "Please allow Overlay permission", Toast.LENGTH_LONG).show()
                                        startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                                    } else if (!hasUsageAccess()) {
                                        Toast.makeText(this@MainActivity, "Please allow Usage Access permission", Toast.LENGTH_LONG).show()
                                        startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                                    } else {
                                        val svc = Intent(this@MainActivity, FloatingOverlayService::class.java).apply {
                                            putExtra("GAME_NAME", game.name)
                                            putExtra("GAME_PKG", game.packageName)
                                            putExtra("SHOW_LAUNCH_ANIM", true)
                                        }
                                        startForegroundService(svc)
                                        val launch = packageManager.getLaunchIntentForPackage(game.packageName)
                                        if (launch != null) startActivity(launch)
                                        else Toast.makeText(this@MainActivity, "Game not installed!", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                onActivateClick = { showActivation = true },
                                onRootActivateClick = {
                                    RootActivator.activate(
                                        ctx = this@MainActivity,
                                        onProgress = { msg -> Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show() },
                                        onResult = { ok, msg ->
                                            isActivatedState = ok || AdbState.isActivated
                                            isRootState = RootActivator.isRootMode
                                            Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
                                        }
                                    )
                                }
                            )
                            1 -> Box(Modifier.fillMaxSize().padding(bottom = 86.dp)) { SensitivityScreen() }
                            2 -> Box(Modifier.fillMaxSize().padding(bottom = 86.dp)) {
                                DevicesAndActivationScreen(onOpenActivation = { showActivation = true })
                            }
                            3 -> Box(Modifier.fillMaxSize().padding(bottom = 86.dp)) { YouScreen() }
                            4 -> Box(Modifier.fillMaxSize().padding(bottom = 86.dp)) {
                                SettingsScreen(isFireMode = isFireMode, onToggleTheme = { fire -> isFireMode = fire; themePrefs.edit().putBoolean("fire_mode", fire).apply() })
                            }
                        }
                    }

                    // HarmonyOS Floating Frosted Glass Pill Dock
                    GlassFloatingDock(
                        selectedTab = selectedTab,
                        onSelect = { selectedTab = it },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    )
                    }
                }

                if (showPicker) {
                    GamePickerDialog(
                        installedApps = installedApps,
                        onDismiss = { showPicker = false },
                        onSelect = { selected ->
                            if (games.none { it.packageName == selected.packageName }) {
                                games.add(selected)
                                GameStorage.saveGames(this@MainActivity, games)
                            }
                            showPicker = false
                        }
                    )
                }

                if (showActivation) {
                    WirelessActivationDialog(onDismiss = { showActivation = false })
                }
            }
        }
    }
}

@Composable
private fun GlassFloatingDock(
    selectedTab: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalNexusGlass.current
    val items = listOf(
        Triple(0, "Home", Icons.Default.Home),
        Triple(1, "Sens", Icons.Default.Tune),
        Triple(2, "Devices", Icons.Default.Devices),
        Triple(3, "You", Icons.Default.Person),
        Triple(4, "Settings", Icons.Default.Settings)
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .shadow(16.dp, RoundedCornerShape(30.dp), ambientColor = Color.Black.copy(alpha = 0.14f))
            .clip(RoundedCornerShape(30.dp))
            .background(glass.dockBg)
            .border(1.2.dp, glass.glassBorder, RoundedCornerShape(30.dp))
            .padding(horizontal = 8.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceAround,
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEach { (idx, label, icon) ->
            DockItem(
                label = label,
                icon = icon,
                selected = selectedTab == idx,
                onClick = { onSelect(idx) }
            )
        }
    }
}

@Composable
private fun DockItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    val glass = LocalNexusGlass.current
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(22.dp))
            .background(if (selected) glass.accentSoft else Color.Transparent)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            icon,
            contentDescription = label,
            tint = if (selected) glass.accent else glass.textSecondary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.height(2.dp))
        Text(
            label,
            color = if (selected) glass.accent else glass.textSecondary,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium
        )
        Spacer(Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .size(if (selected) 5.dp else 0.dp)
                .clip(androidx.compose.foundation.shape.CircleShape)
                .background(glass.accent)
        )
    }
}
