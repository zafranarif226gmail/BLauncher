package com.movtery.zalithlauncher.game.launch

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.nio.file.AtomicMoveNotSupportedException
import java.util.Properties

/** Real per-instance options.txt changes. Disabling restores pre-override settings. */
object GameFpsOptions {
    private val keys = listOf("maxFps", "enableVsync")
    fun apply(optionsFile: File, enabled: Boolean, target: Int, disableVsync: Boolean) {
        val backup = File(optionsFile.parentFile, ".blauncher-fps.properties")
        if (!enabled && !backup.exists()) return
        val lines = if (optionsFile.exists()) optionsFile.readLines().toMutableList() else mutableListOf()
        fun get(key: String) = lines.lastOrNull { it.startsWith("$key:") }?.substringAfter(':')
        fun set(key: String, value: String?) {
            lines.removeAll { it.startsWith("$key:") }
            if (value != null) lines.add("$key:$value")
        }
        val original = Properties()
        if (backup.exists()) backup.inputStream().use { original.load(it) }
        else {
            keys.forEach { key -> get(key)?.let { original.setProperty(key, it) } }
            original.setProperty("format", "1")
            val text = java.io.StringWriter().also { original.store(it, "BLauncher original FPS options") }.toString()
            atomicWrite(backup, text)
        }
        check(original.getProperty("format") == "1") { "Invalid FPS backup" }
        if (enabled) {
            set("maxFps", target.coerceIn(1, 900).toString())
            set("enableVsync", if (disableVsync) "false" else original.getProperty("enableVsync"))
        } else keys.forEach { set(it, original.getProperty(it)) }
        atomicWrite(optionsFile, lines.joinToString("\n", postfix = "\n"))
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
