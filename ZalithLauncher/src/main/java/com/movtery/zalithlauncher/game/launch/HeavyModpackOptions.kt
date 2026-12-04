package com.movtery.zalithlauncher.game.launch

import com.blauncher.core.RustLauncherCore
import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** Per-game reversible filesystem adapter. Rust owns transformations, not Android I/O. */
object HeavyModpackOptions {
    private const val HEADER = "# BLauncher heavy profile baseline v1\n"
    private const val MAX_BYTES = 4L * 1024 * 1024

    fun apply(options: File, enabled: Boolean) {
        val backup = File(options.parentFile, ".blauncher-heavy-options.txt")
        if (!enabled && !backup.exists()) return
        require(!options.exists() || options.length() <= MAX_BYTES) { "Game options are too large" }
        require(!backup.exists() || backup.length() <= MAX_BYTES + HEADER.length) { "Heavy profile backup is too large" }
        val current = if (options.exists()) options.readText(Charsets.UTF_8) else ""
        val original = if (backup.exists()) {
            val saved = backup.readText(Charsets.UTF_8)
            check(saved.startsWith(HEADER)) { "Invalid heavy profile backup; keep it for recovery" }
            saved.removePrefix(HEADER)
        } else current
        // Validate both inputs before saving a baseline or changing game options.
        val planned = RustLauncherCore.transformHeavyOptions(current, original, enabled)
        if (!backup.exists()) atomicWrite(backup, HEADER + original)
        atomicWrite(options, planned)
        check(options.readText(Charsets.UTF_8) == planned) { "Heavy profile options verification failed" }
        if (!enabled) check(backup.delete()) { "Could not clear heavy profile backup" }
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
