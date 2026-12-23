package com.nexus.gameplayer.service

object ActiveGameState {
    @Volatile var isRunning: Boolean = false
    @Volatile var currentPkg: String = "default"
    @Volatile var cachedNodes: List<KeyNode> = emptyList()
}
