package com.movtery.zalithlauncher.game.download.wow

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.io.RandomAccessFile
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

/** Stages all files; never merges into or overwrites an existing non-empty mods directory. */
object WowTransaction {
    suspend fun sha512(file: File): String {
        val digest = MessageDigest.getInstance("SHA-512")
        file.inputStream().use { input ->
            val bytes = ByteArray(65536)
            while (true) {
                currentCoroutineContext().ensureActive()
                val n = input.read(bytes)
                if (n < 0) break
                digest.update(bytes, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun requireEmpty(mods: File) {
        check(!Files.isSymbolicLink(mods.toPath())) { "The mods folder must not be a symbolic link" }
        check(!mods.exists() || (mods.isDirectory && mods.listFiles()?.isEmpty() == true)) {
            "This game folder already contains mods or other files. Use a clean, isolated Forge 1.20.1 instance; wow! will not delete or replace your files."
        }
    }

    suspend fun install(
        gameDir: File,
        plan: WowPlan,
        roots: List<WowRoot>,
        download: suspend (WowFile, File) -> Unit,
        beforeCommit: () -> Unit = {},
        platformCheck: (List<Pair<WowVersion, File>>) -> Unit = {},
        progress: suspend (String) -> Unit = {}
    ): String {
        check(gameDir.isDirectory) { "Game directory does not exist" }
        val mods = File(gameDir, "mods")
        RandomAccessFile(File(gameDir, ".blauncher-wow.lock"), "rw").use { lockFile ->
            val lock = lockFile.channel.tryLock() ?: error("Another wow! installation is running")
            lock.use {
                check(!Files.isSymbolicLink(mods.toPath())) { "The mods folder must not be a symbolic link" }
                val expected = plan.versions.map { it.file() }
                // Idempotent retry only when the directory contains this exact verified pack.
                val existing = mods.listFiles()?.map { it.name }?.toSet()
                if (existing == expected.map { it.filename }.toSet() + ".blauncher-wow.txt" && expected.all {
                    val file = File(mods, it.filename)
                    !Files.isSymbolicLink(file.toPath()) && file.isFile && file.length() == it.size && sha512(file).equals(it.hashes["sha512"], true)
                }) {
                    platformCheck(plan.versions.map { it to File(mods, it.file().filename) })
                    return "The requested pack is already installed and its files pass SHA-512 verification. Gameplay compatibility is still unverified."
                }
                requireEmpty(mods)
                val total = expected.sumOf { it.size }
                check(total <= 512L * 1024 * 1024) { "Modpack download exceeds the safety limit" }
                check(gameDir.usableSpace >= total + 64L * 1024 * 1024) { "Not enough storage for staged mod downloads" }
                val stage = Files.createTempDirectory(gameDir.toPath(), ".blauncher-wow-").toFile()
                try {
                    val stagedMods = File(stage, "mods").apply { check(mkdir()) }
                    val files = mutableListOf<Pair<WowVersion, File>>()
                    for ((index, version) in plan.versions.withIndex()) {
                        currentCoroutineContext().ensureActive()
                        val spec = version.file()
                        progress("Downloading ${index + 1}/${expected.size}: ${spec.filename}")
                        val output = File(stagedMods, spec.filename)
                        download(spec, output)
                        check(output.length() == spec.size && sha512(output).equals(spec.hashes["sha512"], true)) {
                            "Download integrity check failed for ${spec.filename}. No mods were changed."
                        }
                        files += version to output
                    }
                    progress("Checking Forge dependency ranges and bundled libraries…")
                    WowJarValidator.validate(files, roots, plan.rootVersions)
                    platformCheck(files)
                    File(stagedMods, ".blauncher-wow.txt").writeText(
                        "BLauncher wow! experimental preset v1\nMinecraft 1.20.1 / Forge 47.4.2 / Java 17 64-bit / Android 11+\n" +
                        "Installation verified, not Android physics/gameplay certified.\n" +
                        plan.versions.joinToString("\n") { "${it.projectId} ${it.id} ${it.number} ${it.file().filename} sha512=${it.file().hashes["sha512"]}" } + "\n"
                    )
                    beforeCommit()
                    requireEmpty(mods) // Check again in case another tool added files during downloads.
                    currentCoroutineContext().ensureActive()
                    // Same filesystem; fail closed if atomic directory rename is unsupported.
                    Files.move(stagedMods.toPath(), mods.toPath(), StandardCopyOption.ATOMIC_MOVE)
                    return "Installed ${expected.size} verified JARs. Native physics and gameplay on Android are NOT certified. Back up worlds and test a new world first."
                } finally { stage.deleteRecursively() }
            }
        }
    }
}
