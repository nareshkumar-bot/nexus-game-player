package com.nexus.gameplayer.data

import android.content.Context

data class UserProfile(
    val isLoggedIn: Boolean = false,
    val name: String = "Guest Gamer",
    val email: String = "Not signed in",
    val isLifetimePro: Boolean = false,
    val vipExpiresAtMs: Long = 0L,
    val adsWatchedToday: Int = 0,
    val lastSyncTime: String = "Never"
) {
    val isVipActive: Boolean get() = isLifetimePro || vipExpiresAtMs > System.currentTimeMillis()
    val remainingHours: Long get() = ((vipExpiresAtMs - System.currentTimeMillis()).coerceAtLeast(0L)) / (1000L * 60L * 60L)
}

object VipManager {
    private const val PREF = "nexus_vip_profile"

    fun load(ctx: Context): UserProfile {
        val p = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        return UserProfile(
            isLoggedIn = p.getBoolean("logged_in", false),
            name = p.getString("name", "Guest Gamer") ?: "Guest Gamer",
            email = p.getString("email", "Not signed in") ?: "Not signed in",
            isLifetimePro = p.getBoolean("lifetime_pro", false),
            vipExpiresAtMs = p.getLong("vip_expires", 0L),
            adsWatchedToday = p.getInt("ads_watched", 0),
            lastSyncTime = p.getString("last_sync", "Never") ?: "Never"
        )
    }

    fun signIn(ctx: Context, name: String, email: String): UserProfile {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putBoolean("logged_in", true)
            .putString("name", name.ifBlank { "Nexus Pro" })
            .putString("email", email.ifBlank { "player@nexus.gg" })
            .apply()
        return load(ctx)
    }

    fun signOut(ctx: Context): UserProfile {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putBoolean("logged_in", false)
            .putString("name", "Guest Gamer")
            .putString("email", "Not signed in")
            .apply()
        return load(ctx)
    }

    fun unlockViaAd(ctx: Context, hours: Int = 24): UserProfile {
        val cur = load(ctx)
        val base = maxOf(System.currentTimeMillis(), cur.vipExpiresAtMs)
        val newExp = base + hours * 3600_000L
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putLong("vip_expires", newExp)
            .putInt("ads_watched", cur.adsWatchedToday + 1)
            .apply()
        return load(ctx)
    }

    fun markSynced(ctx: Context, timestamp: String): UserProfile {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putString("last_sync", timestamp)
            .apply()
        return load(ctx)
    }
}
