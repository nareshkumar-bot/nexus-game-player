package com.nexus.gameplayer.data

import android.content.Context

data class SensitivityConfig(
    val sensX: Int = 100,              // 1 - 200
    val sensY: Int = 100,              // 1 - 200
    val pointerSpeed: Int = 50,        // 1 - 100
    val accelerationEnabled: Boolean = false,
    val accelerationCurve: Float = 1.35f, // 1.0 - 2.5
    val smoothMovement: Boolean = true
)

object SensitivityPrefs {
    private const val PREF = "nexus_sensitivity_v2"

    fun load(ctx: Context): SensitivityConfig {
        val p = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        return SensitivityConfig(
            sensX = p.getInt("sens_x", 100).coerceIn(1, 200),
            sensY = p.getInt("sens_y", 100).coerceIn(1, 200),
            pointerSpeed = p.getInt("pointer_speed", 50).coerceIn(1, 100),
            accelerationEnabled = p.getBoolean("accel_on", false),
            accelerationCurve = p.getFloat("accel_curve", 1.35f).coerceIn(1.0f, 2.5f),
            smoothMovement = p.getBoolean("smooth_on", true)
        )
    }

    fun save(ctx: Context, cfg: SensitivityConfig) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putInt("sens_x", cfg.sensX.coerceIn(1, 200))
            .putInt("sens_y", cfg.sensY.coerceIn(1, 200))
            .putInt("pointer_speed", cfg.pointerSpeed.coerceIn(1, 100))
            .putBoolean("accel_on", cfg.accelerationEnabled)
            .putFloat("accel_curve", cfg.accelerationCurve.coerceIn(1.0f, 2.5f))
            .putBoolean("smooth_on", cfg.smoothMovement)
            .apply()
    }

    fun reset(ctx: Context): SensitivityConfig {
        val def = SensitivityConfig()
        save(ctx, def)
        return def
    }
}
