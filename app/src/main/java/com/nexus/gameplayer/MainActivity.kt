package com.nexus.gameplayer

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.nexus.gameplayer.data.GameStorage
import com.nexus.gameplayer.service.FloatingOverlayService
import com.nexus.gameplayer.theme.NexusTheme
import com.nexus.gameplayer.ui.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var isDarkTheme by remember { mutableStateOf(true) }
            var selectedTab by remember { mutableIntStateOf(0) }
            var showPicker by remember { mutableStateOf(false) }
            val games = remember { mutableStateListOf<GameItem>().apply { addAll(GameStorage.loadGames(this@MainActivity)) } }
            val installedApps = remember { GameStorage.getInstalledApps(this@MainActivity) }

            NexusTheme(darkTheme = isDarkTheme) {
                Scaffold(
                    bottomBar = {
                        NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                            NavigationBarItem(selected = selectedTab == 0, onClick = { selectedTab = 0 }, icon = { Icon(Icons.Default.Home, null) }, label = { Text("HOME") })
                            NavigationBarItem(selected = selectedTab == 1, onClick = { selectedTab = 1 }, icon = { Icon(Icons.Default.Devices, null) }, label = { Text("DEVICES") })
                            NavigationBarItem(selected = selectedTab == 2, onClick = { selectedTab = 2 }, icon = { Icon(Icons.Default.Settings, null) }, label = { Text("SETTINGS") })
                        }
                    }
                ) { padding ->
                    Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                        when (selectedTab) {
                            0 -> HomeScreen(
                                games = games,
                                isActivated = false,
                                onAddGameClick = { showPicker = true },
                                onPlayGame = { game ->
                                    if (!Settings.canDrawOverlays(this@MainActivity)) {
                                        Toast.makeText(this@MainActivity, "Overlay permission allow karo", Toast.LENGTH_LONG).show()
                                        startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                                    } else {
                                        val svc = Intent(this@MainActivity, FloatingOverlayService::class.java).apply {
                                            putExtra("GAME_NAME", game.name)
                                            putExtra("GAME_PKG", game.packageName)
                                        }
                                        startForegroundService(svc)
                                        val launch = packageManager.getLaunchIntentForPackage(game.packageName)
                                        if (launch != null) startActivity(launch)
                                        else Toast.makeText(this@MainActivity, "Game not installed!", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                onActivateClick = { Toast.makeText(this@MainActivity, "Wireless ADB next update mein!", Toast.LENGTH_SHORT).show() }
                            )
                            1 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("Keyboard & Mouse Hardware Config", color = MaterialTheme.colorScheme.onBackground)
                            }
                            2 -> SettingsScreen(isDarkTheme = isDarkTheme, onToggleTheme = { isDarkTheme = !isDarkTheme })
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
            }
        }
    }
}
