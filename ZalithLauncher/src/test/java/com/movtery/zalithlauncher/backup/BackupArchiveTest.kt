package com.movtery.zalithlauncher.backup

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

class BackupArchiveTest {
    @get:Rule val temp = TemporaryFolder()
    private val password get() = "correct backup passphrase".toCharArray()
    private fun fixture(): File {
        val root = temp.newFolder()
        File(root, "saves/My world/playerdata").mkdirs()
        File(root, "saves/My world/playerdata/player.dat").writeText("private-player-content")
        File(root, "modpack.zip").writeBytes(ByteArray(2 * 1024 * 1024 + 19) { (it % 251).toByte() })
        File(root, "options.txt").writeText("maxFps:120\n")
        return root
    }
    private fun make(root: File = fixture()): File = File(temp.newFolder(), "backup.zip").also {
        BackupArchive.create(listOf(BackupArchive.Source("game", root)), it, password)
    }
    private fun rewrite(source: File, change: (String, ByteArray) -> ByteArray, extra: Boolean = false): File {
        val out = File(temp.newFolder(), "modified.zip")
        ZipFile(source).use { zip -> ZipOutputStream(out.outputStream()).use { target ->
            zip.entries().asSequence().forEach { entry ->
                target.putNextEntry(ZipEntry(entry.name)); target.write(change(entry.name, zip.getInputStream(entry).readBytes())); target.closeEntry()
            }
            if (extra) { target.putNextEntry(ZipEntry("../evil")); target.write(byteArrayOf(1)); target.closeEntry() }
        } }
        return out
    }
    private fun rejected(archive: File, pass: CharArray = password) {
        val stage = File(temp.newFolder(), "stage")
        try { BackupArchive.extractVerified(archive, pass, stage); fail("Unsafe archive accepted") }
        catch (_: Exception) { assertFalse("Failed staging must be cleaned up", stage.exists()) }
    }
    @Test fun fullRoundTripIncludesWorldsPlayersModsAndChecksums() {
        val source = fixture(); val archive = make(source); val stage = File(temp.newFolder(), "restore")
        val manifest = BackupArchive.extractVerified(archive, password, stage)
        assertEquals(3, manifest.files.size)
        source.walkTopDown().filter { it.isFile }.forEach {
            assertArrayEquals(it.readBytes(), File(stage, "game/" + it.relativeTo(source).invariantSeparatorsPath).readBytes())
        }
    }
    @Test fun namesAndAccountDataAreNotPlaintextInZip() {
        val archive = make()
        val raw = archive.readBytes().toString(Charsets.ISO_8859_1)
        assertFalse(raw.contains("private-player-content")); assertFalse(raw.contains("My world"))
        ZipFile(archive).use { assertEquals(5, it.size()) }
    }
    @Test fun wrongPasswordNeverChangesLiveData() {
        val live = File(temp.newFolder(), "live.dat").apply { writeText("keep me") }
        rejected(make(), "a different wrong password".toCharArray())
        assertEquals("keep me", live.readText())
    }
    @Test fun tamperedCiphertextIsRejectedEvenWithValidZipCrc() {
        rejected(rewrite(make(), { name, bytes -> if (name == "data/000000") bytes.apply { this[lastIndex] = (last().toInt() xor 1).toByte() } else bytes }))
    }
    @Test fun truncatedEncryptedStreamIsRejected() {
        rejected(rewrite(make(), { name, bytes -> if (name == "data/000000") bytes.copyOf(bytes.size - 32) else bytes }))
    }
    @Test fun extraAndTraversalEntriesAreRejected() { rejected(rewrite(make(), { _, bytes -> bytes }, extra = true)) }
    @Test fun unsafePathsAreRejected() {
        for (name in listOf("../world", "/world", "a/../b", "a//b", "C:/world", "a\\b", "a/./b", "a\u0000b")) assertFalse(name, BackupArchive.safePath(name))
        assertTrue(BackupArchive.safePath("game/saves/My world/playerdata/player.dat"))
    }
    @Test fun symlinkDoesNotLeakExternalFiles() {
        val root = temp.newFolder(); val outside = temp.newFile().apply { writeText("private outside") }
        Files.createSymbolicLink(File(root, "link").toPath(), outside.toPath())
        val out = File(temp.newFolder(), "bad.zip")
        try { BackupArchive.create(listOf(BackupArchive.Source("app", root)), out, password); fail("Symlink accepted") }
        catch (_: IllegalArgumentException) { assertFalse(out.exists()); assertFalse(File(out.path + ".incomplete").exists()) }
    }
    @Test fun executablePermissionIsRestoredForRuntimeBinaries() {
        val root = fixture(); val binary = File(root, "java").apply { writeText("test runtime binary"); setExecutable(true, true) }
        assertTrue(binary.canExecute())
        val stage = File(temp.newFolder(), "stage")
        BackupArchive.extractVerified(make(root), password, stage)
        assertTrue(File(stage, "game/java").canExecute())
    }
    @Test fun weakPasswordIsNotAcceptedForExport() {
        val out = File(temp.newFolder(), "bad.zip")
        try { BackupArchive.create(listOf(BackupArchive.Source("app", fixture())), out, "short".toCharArray()); fail("Weak password accepted") }
        catch (_: IllegalArgumentException) { assertFalse(out.exists()) }
    }
    @Test fun excludedDeviceSettingsDirectoryDoesNotEnterArchive() {
        val root = fixture(); File(root, "mmkv").mkdirs(); File(root, "mmkv/live").writeText("not a stable snapshot")
        val out = File(temp.newFolder(), "backup.zip")
        val info = BackupArchive.create(listOf(BackupArchive.Source("app", root, setOf("mmkv"))), out, password)
        assertFalse(info.files.any { it.path.contains("mmkv") })
    }
}
