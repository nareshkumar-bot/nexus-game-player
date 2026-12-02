package com.nexus.gameplayer.data

import android.content.Context
import android.content.Intent
import com.nexus.gameplayer.ui.GameItem

object GameStorage {
    private const val PREF = "nexus_games_pref"
    private const val KEY = "saved_games"

    fun loadGames(context: Context): List<GameItem> {
        val raw = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .getString(KEY, "") ?: ""
        if (raw.isBlank()) return emptyList()
        return raw.split(";;").mapNotNull { entry ->
            val parts = entry.split("|")
            if (parts.size == 2) GameItem(parts[0], parts[1]) else null
        }
    }

    fun saveGames(context: Context, games: List<GameItem>) {
        val raw = games.joinToString(";;") { "${it.name}|${it.packageName}" }
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit().putString(KEY, raw).apply()
    }

    fun getInstalledApps(context: Context): List<GameItem> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(intent, 0)
            .map { info ->
                GameItem(
                    name = info.loadLabel(pm).toString(),
                    packageName = info.activityInfo.packageName
                )
            }
            .filter { it.packageName != context.packageName }
            .distinctBy { it.packageName }
            .sortedBy { it.name.lowercase() }
    }
}
