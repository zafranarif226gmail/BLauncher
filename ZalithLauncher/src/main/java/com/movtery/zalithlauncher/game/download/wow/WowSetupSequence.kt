package com.movtery.zalithlauncher.game.download.wow

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.nio.file.Files
import java.util.UUID

/** Structured ordering: never start mods before the awaited game install succeeds. */
object WowSetupSequence {
    suspend fun <T> run(installGame: suspend () -> T, installMods: suspend (T) -> String): String {
        currentCoroutineContext().ensureActive()
        val game = installGame()
        currentCoroutineContext().ensureActive()
        return installMods(game)
    }
}

/** Only reuse owned, completed game installations; never erase an old/partial/user instance. */
object WowInstanceStore {
    const val OWNER = ".blauncher-wow-owner"
    const val READY = ".blauncher-wow-game-ready"
    private const val TOKEN = "BLauncher wow automatic game install v1"
    data class Reservation(val directory: File, val existing: Boolean)
    private fun token(preset: WowPreset) = if (preset == WowPreset.FULL_PHYSICS) TOKEN else "$TOKEN:${preset.instanceKey}"
    private fun owns(file: File, expected: String) = !Files.isSymbolicLink(file.toPath()) &&
        file.isFile && file.length() < 128 && file.readText() == expected

    fun reserve(versions: File, preset: WowPreset = WowPreset.FULL_PHYSICS, usable: (File) -> Boolean): Reservation {
        val expected = token(preset)
        check(versions.isDirectory || versions.mkdirs()) { "Cannot create versions directory" }
        val existing = versions.listFiles().orEmpty().firstOrNull {
            it.isDirectory && !Files.isSymbolicLink(it.toPath()) &&
                owns(File(it, OWNER), expected) && owns(File(it, READY), expected) && usable(it)
        }
        if (existing != null) return Reservation(existing, true)
        val directory = File(versions, "BLauncher-wow-${preset.instanceKey}-1.20.1-Forge-47.4.2-${UUID.randomUUID().toString().take(8)}")
        check(directory.mkdir()) { "Cannot reserve a new isolated wow! instance" }
        File(directory, OWNER).writeText(expected)
        return Reservation(directory, false)
    }
    fun markReady(directory: File, preset: WowPreset = WowPreset.FULL_PHYSICS) {
        check(owns(File(directory, OWNER), token(preset))) { "Not a managed wow! instance" }
        File(directory, READY).writeText(token(preset))
    }
}
