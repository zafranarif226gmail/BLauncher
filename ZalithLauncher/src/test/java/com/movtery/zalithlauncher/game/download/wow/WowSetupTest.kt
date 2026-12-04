package com.movtery.zalithlauncher.game.download.wow

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class WowSetupTest {
    @Test fun modsStartOnlyAfterSuccessfulAwaitedGameInstall() = runBlocking {
        val events = mutableListOf<String>()
        assertEquals("done", WowSetupSequence.run(
            installGame = { events += "Minecraft"; events += "Forge"; "verified game" },
            installMods = { game -> assertEquals("verified game", game); events += "mods"; "done" }
        ))
        assertEquals(listOf("Minecraft", "Forge", "mods"), events)
        try {
            WowSetupSequence.run(installGame = { error("Forge failed") }, installMods = { _: Nothing -> fail("Must not install mods"); "bad" })
            fail("Expected failure")
        } catch (_: IllegalStateException) { }
        try {
            WowSetupSequence.run(installGame = { throw CancellationException("cancel") }, installMods = { _: Nothing -> fail("Must not install mods"); "bad" })
            fail("Expected cancellation")
        } catch (_: CancellationException) { }
    }

    @Test fun reservationsPreserveUnownedPartialAndCompletedInstances() {
        val root = Files.createTempDirectory("wow-reservation").toFile()
        try {
            val user = File(root, "my-world").apply { mkdir() }
            File(user, "save.dat").writeText("keep")
            val first = WowInstanceStore.reserve(root) { true }
            assertFalse(first.existing)
            val second = WowInstanceStore.reserve(root) { true }
            assertNotEquals(first.directory, second.directory)
            WowInstanceStore.markReady(first.directory)
            val third = WowInstanceStore.reserve(root) { true }
            assertTrue(third.existing)
            assertEquals(first.directory, third.directory)
            val changed = WowInstanceStore.reserve(root) { false }
            assertFalse(changed.existing)
            assertEquals("keep", File(user, "save.dat").readText())
            assertTrue(second.directory.exists())
        } finally { root.deleteRecursively() }
    }

    private fun elf(machine: Int, android: Boolean, glibc: Boolean = false): ByteArray {
        val header = ByteArray(64)
        header[0] = 0x7f; header[1] = 69; header[2] = 76; header[3] = 70
        header[4] = 2; header[5] = 1
        header[18] = machine.toByte(); header[19] = (machine shr 8).toByte()
        return header + (if (android) ".note.android.ident" else "") .toByteArray() + (if (glibc) "libc.so.6 GLIBC_2.17" else "").toByteArray()
    }
    private fun jar(file: File, entries: Map<String, ByteArray>) {
        ZipOutputStream(file.outputStream()).use { output ->
            entries.forEach { (path, bytes) -> output.putNextEntry(ZipEntry(path)); output.write(bytes); output.closeEntry() }
        }
    }
    @Test fun nativeChecksRejectDesktopWrongCpuUnknownAndMissingPhysics() {
        val root = Files.createTempDirectory("wow-native").toFile()
        try {
            val file = File(root, "physics.jar")
            jar(file, mapOf("linux/libphysics.so" to elf(62, false, true)))
            assertFalse(WowNativeCompatibility.inspect(listOf(file), 183, true).canActivate)
            assertFalse(WowNativeCompatibility.inspect(listOf(file), 62, true).canActivate)
            jar(file, mapOf("android/libphysics.so" to elf(183, true, true)))
            assertFalse(WowNativeCompatibility.inspect(listOf(file), 183, true).canActivate)
            jar(file, mapOf("unknown/libphysics.so" to elf(183, false)))
            assertFalse(WowNativeCompatibility.inspect(listOf(file), 183, true).canActivate)
            jar(file, emptyMap())
            assertFalse(WowNativeCompatibility.inspect(listOf(file), 183, true).canActivate)
            assertTrue(WowNativeCompatibility.inspect(listOf(file), 183, false).canActivate)
            jar(file, mapOf("android/libphysics.so" to elf(183, true)))
            assertTrue(WowNativeCompatibility.inspect(listOf(file), 183, true).canActivate)
            assertFalse(WowNativeCompatibility.inspect(listOf(file), 62, true).canActivate)
            val nested = File(root, "nested.jar")
            jar(nested, mapOf("META-INF/jarjar/physics.jar" to file.readBytes()))
            assertTrue(WowNativeCompatibility.inspect(listOf(nested), 183, true).canActivate)
            val report = File(root, "report.txt")
            try { WowNativeCompatibility.requireCompatible(listOf(nested), 62, true, report); fail("Must block wrong CPU") }
            catch (_: IllegalStateException) { }
            assertTrue(report.readText().contains("BLOCKED:"))
            assertFalse(root.listFiles()!!.any { it.name.startsWith("wow-native-") })
        } finally { root.deleteRecursively() }
    }
}
