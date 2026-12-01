package com.nexus.gameplayer

import android.os.Bundle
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
import com.nexus.gameplayer.theme.NexusTheme
import com.nexus.gameplayer.ui.GameItem
import com.nexus.gameplayer.ui.HomeScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var isDarkTheme by remember { mutableStateOf(true) }
            var selectedTab by remember { mutableIntStateOf(0) }
            val games = remember {
                mutableStateListOf(
                    GameItem("Free Fire MAX", "com.dts.freefiremax"),
                    GameItem("BGMI", "com.pubg.imobile")
                )
            }

            NexusTheme(darkTheme = isDarkTheme) {
                Scaffold(
                    bottomBar = {
                        NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                            NavigationBarItem(
                                selected = selectedTab == 0,
                                onClick = { selectedTab = 0 },
                                icon = { Icon(Icons.Default.Home, null) },
                                label = { Text("HOME") }
                            )
                            NavigationBarItem(
                                selected = selectedTab == 1,
                                onClick = { selectedTab = 1 },
                                icon = { Icon(Icons.Default.Devices, null) },
                                label = { Text("DEVICES") }
                            )
                            NavigationBarItem(
                                selected = selectedTab == 2,
                                onClick = { selectedTab = 2 },
                                icon = { Icon(Icons.Default.Settings, null) },
                                label = { Text("SETTINGS") }
                            )
                        }
                    }
                ) { padding ->
                    Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                        when (selectedTab) {
                            0 -> HomeScreen(
                                games = games,
                                isDarkTheme = isDarkTheme,
                                isActivated = false,
                                onToggleTheme = { isDarkTheme = !isDarkTheme },
                                onAddGameClick = {
                                    Toast.makeText(this@MainActivity, "Game Picker next step mein", Toast.LENGTH_SHORT).show()
                                },
                                onPlayGame = { game ->
                                    Toast.makeText(this@MainActivity, "Launching ${game.name}...", Toast.LENGTH_SHORT).show()
                                },
                                onActivateClick = {
                                    Toast.makeText(this@MainActivity, "Wireless ADB Milestone 3 mein", Toast.LENGTH_SHORT).show()
                                }
                            )
                            1 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("Keyboard & Mouse Hardware Config", color = MaterialTheme.colorScheme.onBackground)
                            }
                            2 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("Nexus Game Player Settings", color = MaterialTheme.colorScheme.onBackground)
                            }
                        }
                    }
                }
            }
        }
    }
}
