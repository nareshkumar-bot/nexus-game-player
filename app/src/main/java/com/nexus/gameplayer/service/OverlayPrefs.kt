package com.nexus.gameplayer.service

import android.content.Context

data class KeyNode(val label: String, var x: Float, var y: Float)

object OverlayPrefs {
    private const val PREF = "nexus_overlay_prefs"

    fun getEdge(ctx: Context): String =
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("edge_pos", "LEFT") ?: "LEFT"

    fun setEdge(ctx: Context, edge: String) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString("edge_pos", edge).apply()
    }

    fun saveNodes(ctx: Context, pkg: String, nodes: List<KeyNode>) {
        val raw = nodes.joinToString(";;") { "${it.label}|${it.x}|${it.y}" }
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString("map_$pkg", raw).apply()
    }

    fun loadNodes(ctx: Context, pkg: String): MutableList<KeyNode> {
        val raw = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("map_$pkg", "") ?: ""
        if (raw.isBlank()) {
            return mutableListOf(
                KeyNode("WASD", 160f, 520f),
                KeyNode("FIRE", 700f, 500f),
                KeyNode("SPACE", 720f, 340f),
                KeyNode("R", 560f, 340f)
            )
        }
        return raw.split(";;").mapNotNull {
            val p = it.split("|")
            if (p.size == 3) KeyNode(p[0], p[1].toFloatOrNull() ?: 200f, p[2].toFloatOrNull() ?: 200f) else null
        }.toMutableList()
    }
}
