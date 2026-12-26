package com.nexus.gameplayer.service

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class KeyNode(
    var label: String = "Empty",
    var x: Float = 400f,
    var y: Float = 300f,
    var kind: String = "TOUCH",
    var touchMode: String = "Press",
    var tapDuration: Int = 50,
    var tapInterval: Int = 50,
    var resetView: Boolean = false,
    var resetJoy: Boolean = false,
    var switchMouse: Boolean = false,
    var endX: Float = 560f,
    var endY: Float = 300f,
    var swipeSpeed: Int = 120,
    var radius: Int = 180,
    var stopOpposite: Boolean = true,
    var keyUp: String = "W",
    var keyDown: String = "S",
    var keyLeft: String = "A",
    var keyRight: String = "D",
    var sensX: Int = 100,
    var sensY: Int = 100,
    var resetViewKey: String = "Empty",
    var mousePosMode: String = "Center",
    var preventFreeze: Boolean = true,
    var premiumSens: Boolean = true,
    var releaseDelay: Int = 0,
    var pressDelay: Int = 15,
    var resetOnEdge: Boolean = false,
    var macroName: String = "Macro",
    var macroTermKey: String = "Empty",
    var macroType: String = "Key Down",
    var macroDelayMs: Int = 80,
    var macroRepeat: Int = 3
)

object OverlayPrefs {
    fun isFireMode(ctx: Context): Boolean = ctx.getSharedPreferences("nexus_settings", Context.MODE_PRIVATE).getBoolean("fire_mode", false)
    fun setFireMode(ctx: Context, fire: Boolean) = ctx.getSharedPreferences("nexus_settings", Context.MODE_PRIVATE).edit().putBoolean("fire_mode", fire).apply()
    private const val PREF = "nexus_overlay_prefs"
    fun getPerfMode(ctx: Context) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("perf_mode", "Balanced") ?: "Balanced"
    fun setPerfMode(ctx: Context, mode: String) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString("perf_mode", mode).apply()
    fun getEdge(ctx: Context) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("edge_pos", "LEFT") ?: "LEFT"
    fun setEdge(ctx: Context, edge: String) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString("edge_pos", edge).apply()
    fun getRecoil(ctx: Context) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getInt("recoil_val", 0)
    fun setRecoil(ctx: Context, v: Int) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putInt("recoil_val", v).apply()
    fun getSmoothSens(ctx: Context) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getInt("smooth_sens", 80).coerceIn(0, 100)
    fun setSmoothSens(ctx: Context, v: Int) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putInt("smooth_sens", v.coerceIn(0, 100)).apply()
    fun getPollingRate(ctx: Context) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getInt("polling_rate_hz", 0)
    fun setPollingRate(ctx: Context, hz: Int) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putInt("polling_rate_hz", hz).apply()
    fun getOobScale(ctx: Context) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getInt("oob_scale", 25).coerceIn(5, 100)
    fun setOobScale(ctx: Context, v: Int) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putInt("oob_scale", v.coerceIn(5, 100)).apply()
    fun getHsKey(ctx: Context) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("hs_key", "Empty") ?: "Empty"
    fun setHsKey(ctx: Context, k: String) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString("hs_key", k).apply()
    fun getHsSpeed(ctx: Context) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getInt("hs_speed", 250).coerceIn(0, 1500)
    fun setHsSpeed(ctx: Context, v: Int) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putInt("hs_speed", v.coerceIn(0, 1500)).apply()
    fun getHsLimit(ctx: Context) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getInt("hs_limit", 0).coerceIn(0, 1500)
    fun setHsLimit(ctx: Context, v: Int) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putInt("hs_limit", v.coerceIn(0, 1500)).apply()
    fun getRecoilKey(ctx: Context) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("recoil_key", "Empty") ?: "Empty"
    fun setRecoilKey(ctx: Context, k: String) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString("recoil_key", k).apply()
    fun getRecoilStrength(ctx: Context) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getInt("recoil_strength", 0).coerceIn(-100, 100)
    fun setRecoilStrength(ctx: Context, v: Int) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putInt("recoil_strength", v.coerceIn(-100, 100)).apply()
    fun getRecoilX(ctx: Context) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getInt("recoil_x", 0).coerceIn(-100, 100)
    fun setRecoilX(ctx: Context, v: Int) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putInt("recoil_x", v.coerceIn(-100, 100)).apply()
    fun getRecoilSpeed(ctx: Context) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getInt("recoil_speed", 250).coerceIn(0, 1500)
    fun setRecoilSpeed(ctx: Context, v: Int) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putInt("recoil_speed", v.coerceIn(0, 1500)).apply()
    fun getRecoilLimit(ctx: Context) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getInt("recoil_limit", 0).coerceIn(0, 1500)
    fun setRecoilLimit(ctx: Context, v: Int) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putInt("recoil_limit", v.coerceIn(0, 1500)).apply()
    fun isDndEnabled(ctx: Context) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getBoolean("dnd_game_only", false)
    fun setDndEnabled(ctx: Context, on: Boolean) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putBoolean("dnd_game_only", on).apply()
    fun getLockDim(ctx: Context) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getInt("touch_lock_dim", 5).coerceIn(1, 80)
    fun setLockDim(ctx: Context, v: Int) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putInt("touch_lock_dim", v.coerceIn(1, 80)).apply()
    fun getLockFps(ctx: Context) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getInt("touch_lock_fps", 20).coerceIn(0, 60)
    fun setLockFps(ctx: Context, v: Int) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putInt("touch_lock_fps", v.coerceIn(0, 60)).apply()
    fun getBatteryFps(ctx: Context) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getInt("battery_fps", 30).coerceIn(0, 60)
    fun setBatteryFps(ctx: Context, v: Int) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putInt("battery_fps", v.coerceIn(0, 60)).apply()
    fun getBatteryDim(ctx: Context) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getInt("battery_dim", 20).coerceIn(0, 75)
    fun setBatteryDim(ctx: Context, v: Int) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putInt("battery_dim", v.coerceIn(0, 75)).apply()

    fun saveNodes(ctx: Context, pkg: String, nodes: List<KeyNode>) {
        val arr = JSONArray()
        nodes.forEach { n ->
            arr.put(JSONObject().apply {
                put("label", n.label); put("x", n.x.toDouble()); put("y", n.y.toDouble())
                put("kind", n.kind); put("touchMode", n.touchMode)
                put("tapDuration", n.tapDuration); put("tapInterval", n.tapInterval)
                put("resetView", n.resetView); put("resetJoy", n.resetJoy); put("switchMouse", n.switchMouse)
                put("endX", n.endX.toDouble()); put("endY", n.endY.toDouble()); put("swipeSpeed", n.swipeSpeed)
                put("radius", n.radius); put("stopOpposite", n.stopOpposite)
                put("keyUp", n.keyUp); put("keyDown", n.keyDown); put("keyLeft", n.keyLeft); put("keyRight", n.keyRight)
                put("sensX", n.sensX); put("sensY", n.sensY); put("resetViewKey", n.resetViewKey)
                put("mousePosMode", n.mousePosMode); put("preventFreeze", n.preventFreeze)
                put("premiumSens", n.premiumSens); put("releaseDelay", n.releaseDelay)
                put("pressDelay", n.pressDelay); put("resetOnEdge", n.resetOnEdge)
                put("macroName", n.macroName); put("macroTermKey", n.macroTermKey)
                put("macroType", n.macroType); put("macroDelayMs", n.macroDelayMs); put("macroRepeat", n.macroRepeat)
            })
        }
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString("json_map_$pkg", arr.toString()).apply()
    }

    fun loadNodes(ctx: Context, pkg: String): MutableList<KeyNode> {
        val raw = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("json_map_$pkg", "") ?: ""
        if (raw.isBlank()) {
            return mutableListOf(
                KeyNode("WASD", 140f, 480f, "JOYSTICK", radius = 190),
                KeyNode("R-Ctrl", 520f, 300f, "VIEW", sensX = 350, sensY = 350),
                KeyNode("Mouse-L", 780f, 480f, "TOUCH"),
                KeyNode("SPACE", 780f, 320f, "TOUCH")
            )
        }
        return runCatching {
            val arr = JSONArray(raw)
            MutableList(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                KeyNode(
                    label = o.optString("label", "Empty"), x = o.optDouble("x", 300.0).toFloat(), y = o.optDouble("y", 300.0).toFloat(),
                    kind = o.optString("kind", "TOUCH"), touchMode = o.optString("touchMode", "Press"),
                    tapDuration = o.optInt("tapDuration", 50), tapInterval = o.optInt("tapInterval", 50),
                    resetView = o.optBoolean("resetView", false), resetJoy = o.optBoolean("resetJoy", false), switchMouse = o.optBoolean("switchMouse", false),
                    endX = o.optDouble("endX", 460.0).toFloat(), endY = o.optDouble("endY", 300.0).toFloat(), swipeSpeed = o.optInt("swipeSpeed", 120),
                    radius = o.optInt("radius", 180), stopOpposite = o.optBoolean("stopOpposite", true),
                    keyUp = o.optString("keyUp", "W"), keyDown = o.optString("keyDown", "S"), keyLeft = o.optString("keyLeft", "A"), keyRight = o.optString("keyRight", "D"),
                    sensX = o.optInt("sensX", 320), sensY = o.optInt("sensY", 320), resetViewKey = o.optString("resetViewKey", "Empty"),
                    mousePosMode = o.optString("mousePosMode", "Center"), preventFreeze = o.optBoolean("preventFreeze", true),
                    premiumSens = o.optBoolean("premiumSens", true), releaseDelay = o.optInt("releaseDelay", 0),
                    pressDelay = o.optInt("pressDelay", 15), resetOnEdge = o.optBoolean("resetOnEdge", false),
                    macroName = o.optString("macroName", "Macro"), macroTermKey = o.optString("macroTermKey", "Empty"),
                    macroType = o.optString("macroType", "Key Down"), macroDelayMs = o.optInt("macroDelayMs", 80), macroRepeat = o.optInt("macroRepeat", 3)
                )
            }
        }.getOrDefault(mutableListOf())
    }

    fun exportJson(ctx: Context, pkg: String): String {
        val raw = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("json_map_$pkg", "") ?: ""
        if (raw.isNotBlank()) return raw
        saveNodes(ctx, pkg, loadNodes(ctx, pkg))
        return ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("json_map_$pkg", "[]") ?: "[]"
    }

    fun importJson(ctx: Context, pkg: String, raw: String): Boolean = runCatching {
        val arr = JSONArray(raw)
        if (arr.length() == 0) return false
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString("json_map_$pkg", raw).apply()
        true
    }.getOrDefault(false)
}