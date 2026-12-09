/*
 * Zalith Launcher 2
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.movtery.zalithlauncher.game.launch

import java.io.File
import java.io.IOException

/**
 * Applies a conservative, reversible low-graphics preset to one Minecraft game directory.
 * Unsupported keys are left alone so older/newer game versions can ignore what they do not use.
 */
object FpsBoostPreset {
    private const val OPTIONS_FILE = "options.txt"
    private const val BACKUP_FILE = "options.txt.blauncher-fps-backup"

    fun hasBackup(gameDir: File): Boolean = backupFile(gameDir).isFile

    fun hasUsableOptionsFile(gameDir: File): Boolean {
        val optionsFile = optionsFile(gameDir)
        return optionsFile.isFile && optionsFile.canRead() && optionsFile.canWrite()
    }

    fun canApply(gameDir: File, appFilesDir: File): Boolean =
        !GameSessionState.isGameRunning(gameDir, appFilesDir) && hasUsableOptionsFile(gameDir)

    fun canRestore(gameDir: File, appFilesDir: File): Boolean =
        !GameSessionState.isGameRunning(gameDir, appFilesDir) && hasBackup(gameDir)

    /** Backs up the original options only once, then writes the performance preset. */
    fun apply(gameDir: File, appFilesDir: File) = GameSessionState.withGameStopped(gameDir, appFilesDir) {
        val optionsFile = optionsFile(gameDir)
        check(optionsFile.isFile) {
            "Launch this game version once to create options.txt before applying the FPS Boost preset."
        }
        check(optionsFile.canRead() && optionsFile.canWrite()) {
            "The game options file cannot be read or written."
        }

        val backup = backupFile(gameDir)
        if (!backup.exists()) {
            optionsFile.copyTo(backup, overwrite = false)
        }

        val optimized = optimizeOptionsText(optionsFile.readText())
        replaceFile(optionsFile, optimized)
    }

    /** Restores the exact options.txt snapshot saved before the first apply. */
    fun restore(gameDir: File, appFilesDir: File) = GameSessionState.withGameStopped(gameDir, appFilesDir) {
        val backup = backupFile(gameDir)
        check(backup.isFile) { "No FPS Boost backup exists for this game version." }

        val optionsFile = optionsFile(gameDir)
        replaceFile(optionsFile, backup.readText())
        if (!backup.delete()) {
            throw IOException("The original settings were restored, but the backup file could not be removed.")
        }
    }

    /** Pure transformation kept separate so the option mapping can be unit-tested. */
    internal fun optimizeOptionsText(content: String): String {
        val trailingNewline = content.endsWith('\n')
        val lines = content.split('\n').toMutableList()
        if (trailingNewline && lines.isNotEmpty()) lines.removeAt(lines.lastIndex)

        val optimizedLines = lines.map { line ->
            val lineWithoutCarriageReturn = line.removeSuffix("\r")
            val carriageReturn = if (lineWithoutCarriageReturn.length != line.length) "\r" else ""
            val separator = lineWithoutCarriageReturn.indexOf(':')
            if (separator <= 0) return@map line

            val key = lineWithoutCarriageReturn.substring(0, separator)
            val currentValue = lineWithoutCarriageReturn.substring(separator + 1)
            val optimizedValue = optimizedValue(key, currentValue) ?: return@map line
            lineWithoutCarriageReturn.substring(0, separator + 1) + optimizedValue + carriageReturn
        }

        return optimizedLines.joinToString("\n") + if (trailingNewline) "\n" else ""
    }

    private fun optimizedValue(key: String, current: String): String? = when (key) {
        "renderDistance", "viewDistance" -> "4"
        "simulationDistance" -> "5"
        "particles" -> when (current.trim().lowercase()) {
            "all", "decreased", "minimal" -> "minimal"
            else -> "0"
        }
        "fancyGraphics", "fancyLeaves", "entityShadows", "enableVsync", "graphicsFabulous" -> "false"
        "graphics" -> when (current.trim().lowercase()) {
            "fast", "fancy", "fabulous" -> "fast"
            "true", "false" -> "false"
            else -> if (current.trim().toIntOrNull() != null) "0" else null
        }
        "clouds" -> when (current.trim().lowercase()) {
            "true", "false" -> "false"
            "fast", "fancy", "off" -> "off"
            "0", "1", "2" -> "0"
            else -> null
        }
        "ao" -> when (current.trim().lowercase()) {
            "true", "false" -> "false"
            else -> if (current.trim().toIntOrNull() != null) "0" else null
        }
        "entityDistanceScaling" -> "0.5"
        "biomeBlendRadius", "mipmapLevels" -> "0"
        else -> null
    }

    private fun optionsFile(gameDir: File) = File(gameDir, OPTIONS_FILE)

    private fun backupFile(gameDir: File) = File(gameDir, BACKUP_FILE)

    private fun replaceFile(target: File, contents: String) {
        val parent = target.parentFile ?: throw IOException("The game options file has no parent folder.")
        val temp = File(parent, "${target.name}.blauncher-tmp")
        if (temp.exists() && !temp.delete()) {
            throw IOException("Could not clear the temporary options file.")
        }

        temp.writeText(contents)
        if (!temp.renameTo(target)) {
            temp.delete()
            throw IOException("Could not safely replace ${target.name}.")
        }
    }
}
