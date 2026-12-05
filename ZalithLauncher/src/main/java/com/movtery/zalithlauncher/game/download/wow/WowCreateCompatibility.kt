package com.movtery.zalithlauncher.game.download.wow

import org.tomlj.Toml
import java.io.File
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.StandardOpenOption

/** Flywheel 1.x Forge's supported backend switch, NOT an Android renderer port.
 * Only called for the separately owned Create-only instance. Never rewrites user settings. */
object WowCreateCompatibility {
    const val BACKEND = "flywheel:off"
    const val CONTENT = "# BLauncher Create-only experimental compatibility preset\n" +
        "# Disable Flywheel GPU instancing/indirect rendering; not a gameplay/FPS guarantee.\n" +
        "backend = \"flywheel:off\"\n"

    fun prepare(gameDir: File): File {
        check(gameDir.isDirectory) { "Create-only game directory is missing" }
        val config = File(gameDir, "config")
        check(!Files.isSymbolicLink(config.toPath())) { "Create config directory must not be a symbolic link" }
        check(config.isDirectory || config.mkdir()) { "Cannot create the isolated Create config directory" }
        val file = File(config, "flywheel-client.toml")
        check(!Files.isSymbolicLink(file.toPath())) { "Flywheel config must not be a symbolic link" }
        if (!file.exists()) {
            // CREATE_NEW refuses to replace a config created by another tool during setup.
            FileChannel.open(file.toPath(), StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE).use { channel ->
                val buffer = ByteBuffer.wrap(CONTENT.toByteArray(Charsets.UTF_8))
                while (buffer.hasRemaining()) channel.write(buffer)
                channel.force(true)
            }
        }
        check(file.isFile && file.length() <= 1024 * 1024) { "Invalid or oversized Flywheel config; no existing config was replaced" }
        val parsed = Toml.parse(file.toPath())
        check(!parsed.hasErrors() && parsed.getString("backend") == BACKEND) {
            "The Create-only instance already has different Flywheel settings. Nothing was overwritten. Set the root backend to \"flywheel:off\" in config/flywheel-client.toml before retrying this preset."
        }
        return file
    }
}
