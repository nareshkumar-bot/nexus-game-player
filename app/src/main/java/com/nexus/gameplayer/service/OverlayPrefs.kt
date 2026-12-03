package com.nexus.gameplayer.service

import android.content.Context

data class KeyNode(
    var label: String,
    var x: Float,
    var y: Float,
    var kind: String = "TOUCH",
    var touchMode: String = "Press",
    var sensX: Int = 300,
    var sensY: Int = 300,
    var resetView: Boolean = false,
    var resetJoy: Boolean = false
)

object OverlayPrefs {
    private const val PREF = "nexus_overlay_prefs"

    fun getEdge(ctx: Context): String =
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("edge_pos", "LEFT") ?: "LEFT"

    fun setEdge(ctx: Context, edge: String) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString("edge_pos", edge).apply()
    }

    fun getRecoil(ctx: Context): Int =
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getInt("recoil_val", 0)

    fun setRecoil(ctx: Context, value: Int) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putInt("recoil_val", value).apply()
    }

    fun saveNodes(ctx: Context, pkg: String, nodes: List<KeyNode>) {
        val raw = nodes.joinToString(";;") {
            "${it.label}|${it.x}|${it.y}|${it.kind}|${it.touchMode}|${it.sensX}|${it.sensY}|${it.resetView}|${it.resetJoy}"
        }
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString("map_$pkg", raw).apply()
    }

    fun loadNodes(ctx: Context, pkg: String): MutableList<KeyNode> {
        val raw = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("map_$pkg", "") ?: ""
        if (raw.isBlank()) {
            return mutableListOf(
                KeyNode("WASD", 160f, 520f, "JOYSTICK"),
                KeyNode("VIEW", 520f, 320f, "VIEW", "Press", 300, 300),
                KeyNode("Mouse-L", 760f, 500f, "TOUCH"),
                KeyNode("Space", 760f, 340f, "TOUCH"),
                KeyNode("R", 600f, 340f, "TOUCH")
            )
        }
        return raw.split(";;").mapNotNull { entry ->
            val p = entry.split("|")
            if (p.size >= 3) {
                KeyNode(
                    label = p[0],
                    x = p[1].toFloatOrNull() ?: 200f,
                    y = p[2].toFloatOrNull() ?: 200f,
                    kind = p.getOrNull(3) ?: "TOUCH",
                    touchMode = p.getOrNull(4) ?: "Press",
                    sensX = p.getOrNull(5)?.toIntOrNull() ?: 300,
                    sensY = p.getOrNull(6)?.toIntOrNull() ?: 300,
                    resetView = p.getOrNull(7)?.toBoolean() ?: false,
                    resetJoy = p.getOrNull(8)?.toBoolean() ?: false
                )
            } else null
        }.toMutableList()
    }
}
