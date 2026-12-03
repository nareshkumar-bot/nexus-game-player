package com.nexus.gameplayer.service

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class KeymapProfile(val name: String, val filePath: String, val componentCount: Int, val modifyDate: String)

object KeymapConfigManager {
    private const val SUFFIX = "_config.map"

    fun getProfiles(ctx: Context, pkg: String): List<KeymapProfile> {
        val dir = ctx.filesDir
        val files = dir.listFiles { _, name -> name.startsWith(pkg) && name.endsWith(SUFFIX) } ?: emptyArray()
        
        if (files.isEmpty()) {
            createDefaultProfile(ctx, pkg)
            return getProfiles(ctx, pkg)
        }

        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault())
        return files.map { file ->
            val content = file.readText()
            val nodeCount = if (content.isBlank()) 0 else content.split(";;").size
            val dateStr = sdf.format(Date(file.lastModified()))
            KeymapProfile(
                name = file.name.removePrefix("${pkg}_").removeSuffix(SUFFIX),
                filePath = file.absolutePath,
                componentCount = nodeCount,
                modifyDate = dateStr
            )
        }.sortedByDescending { it.modifyDate }
    }

    private fun createDefaultProfile(ctx: Context, pkg: String) {
        val file = File(ctx.filesDir, "${pkg}_New keymap$SUFFIX")
        file.writeText("WASD|180|520;;FIRE|700|500;;SPACE|720|340;;R|560|340")
    }

    fun saveProfile(ctx: Context, pkg: String, name: String, nodesStr: String) {
        val file = File(ctx.filesDir, "${pkg}_${name}$SUFFIX")
        file.writeText(nodesStr)
    }

    fun deleteProfile(ctx: Context, pkg: String, name: String) {
        val file = File(ctx.filesDir, "${pkg}_${name}$SUFFIX")
        if (file.exists()) file.delete()
    }
}
