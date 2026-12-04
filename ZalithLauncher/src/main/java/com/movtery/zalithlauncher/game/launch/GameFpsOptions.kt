package com.movtery.zalithlauncher.game.launch

import com.blauncher.core.RustLauncherCore
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.nio.file.AtomicMoveNotSupportedException
import java.util.Properties

/** Android file-transaction adapter. FPS option parsing/planning now runs in Rust.
 * Existing per-game Java-properties backups are retained for upgrade compatibility. */
object GameFpsOptions {
    private val keys = listOf("maxFps", "enableVsync")
    fun apply(optionsFile: File, enabled: Boolean, target: Int, disableVsync: Boolean) {
        val backup = File(optionsFile.parentFile, ".blauncher-fps.properties")
        if (!enabled && !backup.exists()) return
        val text = if (optionsFile.exists()) optionsFile.readText() else ""
        val original = Properties()
        if (backup.exists()) backup.inputStream().use { original.load(it) }
        else {
            keys.forEach { key -> RustLauncherCore.readFpsOption(text, key)?.let { original.setProperty(key, it) } }
            original.setProperty("format", "1")
            val text = java.io.StringWriter().also { original.store(it, "BLauncher original FPS options") }.toString()
            atomicWrite(backup, text)
        }
        check(original.getProperty("format") == "1") { "Invalid FPS backup" }
        val planned = RustLauncherCore.transformFpsOptions(
            text, original.getProperty("maxFps"), original.getProperty("enableVsync"),
            enabled, target, disableVsync
        )
        atomicWrite(optionsFile, planned)
        // Read back the real file rather than reporting a UI-only value.
        val saved = optionsFile.readLines()
        if (enabled) check(saved.lastOrNull { it.startsWith("maxFps:") } == "maxFps:${target.coerceIn(1, 900)}")
        if (!enabled) check(backup.delete()) { "Could not clear FPS backup" }
    }

    private fun atomicWrite(file: File, text: String) {
        val temp = File(file.parentFile, file.name + ".blauncher-tmp")
        try {
            temp.outputStream().use { stream ->
                stream.write(text.toByteArray(Charsets.UTF_8))
                stream.fd.sync()
            }
            try {
                Files.move(temp.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        } finally { temp.delete() }
    }
}
