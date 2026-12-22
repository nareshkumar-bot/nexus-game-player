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
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.nexus.gameplayer.adb.AdbState
import com.nexus.gameplayer.data.GameStorage
import com.nexus.gameplayer.service.FloatingOverlayService
import com.nexus.gameplayer.theme.NexusTheme
import com.nexus.gameplayer.ui.*

class MainActivity : ComponentActivity() {
    private fun isKeymapServiceEnabled(): Boolean {
        val enabled = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: ""
        return enabled.contains(packageName)
    }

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
            var isDarkTheme by remember { mutableStateOf(true) }
            var selectedTab by remember { mutableIntStateOf(0) }
            var lastBackMs by remember { mutableLongStateOf(0L) }
            BackHandler {
                if (selectedTab != 0) selectedTab = 0
                else {
                    val now = System.currentTimeMillis()
                    if (now - lastBackMs < 2000L) finish()
                    else { lastBackMs = now; Toast.makeText(this@MainActivity, "Press back again to exit Nexus", Toast.LENGTH_SHORT).show() }
                }
            }
            var showPicker by remember { mutableStateOf(false) }
            var showActivation by remember { mutableStateOf(false) }
            val games = remember { mutableStateListOf<GameItem>().apply { addAll(GameStorage.loadGames(this@MainActivity)) } }
            val installedApps = remember { GameStorage.getInstalledApps(this@MainActivity) }

            NexusTheme(darkTheme = isDarkTheme) {
                Scaffold(
                    bottomBar = {
                        NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                            NavigationBarItem(selected = selectedTab == 0, onClick = { selectedTab = 0 }, icon = { Icon(Icons.Default.Home, null) }, label = { Text("HOME") })
                            NavigationBarItem(selected = selectedTab == 1, onClick = { selectedTab = 1 }, icon = { Icon(Icons.Default.Tune, null) }, label = { Text("SENS") })
                            NavigationBarItem(selected = selectedTab == 2, onClick = { selectedTab = 2 }, icon = { Icon(Icons.Default.Devices, null) }, label = { Text("DEVICES") })
                            NavigationBarItem(selected = selectedTab == 3, onClick = { selectedTab = 3 }, icon = { Icon(Icons.Default.Person, null) }, label = { Text("YOU") })
                            NavigationBarItem(selected = selectedTab == 4, onClick = { selectedTab = 4 }, icon = { Icon(Icons.Default.Settings, null) }, label = { Text("SETTINGS") })
                        }
                    }
                ) { padding ->
                    Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                        when (selectedTab) {
                            0 -> HomeScreen(
                                games = games,
                                isActivated = AdbState.isActivated,
                                onAddGameClick = { showPicker = true },
                                onDeleteGame = { game ->
                                    games.remove(game)
                                    GameStorage.saveGames(this@MainActivity, games)
                                    Toast.makeText(this@MainActivity, "${game.name} removed", Toast.LENGTH_SHORT).show()
                                },
                                onPlayGame = { game ->
                            if (!AdbState.isActivated && !com.nexus.gameplayer.adb.InputInjector.daemonReady) {
                                Toast.makeText(this@MainActivity, "Please activate ADB Engine first!", Toast.LENGTH_SHORT).show()
                                showActivationDialog = true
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
                                onActivateClick = { showActivation = true }
                            )
                            1 -> SensitivityScreen()
                            2 -> DevicesAndActivationScreen(onOpenActivation = { showActivation = true })
                            3 -> YouScreen()
                            4 -> SettingsScreen(isDarkTheme = isDarkTheme, onToggleTheme = { isDarkTheme = !isDarkTheme })
                        }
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
