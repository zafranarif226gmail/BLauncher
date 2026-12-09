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
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.movtery.zalithlauncher.cloud

import com.google.gson.JsonParser
import junit.framework.TestCase.assertEquals
import junit.framework.TestCase.assertFalse
import junit.framework.TestCase.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.nio.file.Files
import java.util.zip.ZipInputStream

class OfflineBackupArchiveWriterTest {
    @Test
    fun archiveContainsFilesAndSha256Manifest() {
        val root = createTempDirectory()
        try {
            val launcherFile = File(root, "launcher/settings.json").apply {
                parentFile!!.mkdirs()
                writeText("{\"theme\":\"dark\"}")
            }
            val worldFile = File(root, "game/worlds/world.dat").apply {
                parentFile!!.mkdirs()
                writeBytes(byteArrayOf(0, 1, 2, 3, 4, 5))
            }
            val plan = planOf(
                PlannedCloudFile("launcher/settings.json", launcherFile, launcherFile.length(), launcherFile.lastModified()),
                PlannedCloudFile("game/worlds/world.dat", worldFile, worldFile.length(), worldFile.lastModified())
            )
            val output = ByteArrayOutputStream()

            OfflineBackupArchiveWriter.write(
                plan = plan,
                appVersion = "2.9-test",
                createdAt = "2026-11-26T00:00:00.000Z",
                output = output
            )

            val entries = readEntries(output.toByteArray())
            assertEquals("{\"theme\":\"dark\"}", String(entries.getValue("launcher/settings.json"), Charsets.UTF_8))
            assertTrue(entries.getValue("game/worlds/world.dat").contentEquals(worldFile.readBytes()))

            val manifest = JsonParser.parseString(String(entries.getValue("manifest.json"), Charsets.UTF_8)).asJsonObject
            assertEquals("blauncher-offline-backup", manifest.get("format").asString)
            assertEquals("complete", manifest.get("status").asString)
            assertEquals(2, manifest.get("file_count").asInt)
            assertEquals(plan.totalBytes, manifest.get("total_bytes").asLong)

            val rows = manifest.getAsJsonArray("files").associateBy { it.asJsonObject.get("relative_path").asString }
            assertEquals(sha256(launcherFile.readBytes()), rows.getValue("launcher/settings.json").asJsonObject.get("sha256").asString)
            assertEquals(sha256(worldFile.readBytes()), rows.getValue("game/worlds/world.dat").asJsonObject.get("sha256").asString)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun changedSourceFileIsRejectedWithoutCompleteManifest() {
        val root = createTempDirectory()
        try {
            val file = File(root, "settings.json").apply { writeText("before") }
            val planned = PlannedCloudFile("launcher/settings.json", file, file.length(), file.lastModified())
            val plan = planOf(planned)
            file.writeText("changed after scan")
            val output = ByteArrayOutputStream()

            try {
                OfflineBackupArchiveWriter.write(
                    plan = plan,
                    appVersion = "2.9-test",
                    createdAt = "2026-11-26T00:00:00.000Z",
                    output = output
                )
                throw AssertionError("Expected a changed source file to abort the export")
            } catch (_: IOException) {
                // Expected: the archive must not claim to be a complete backup.
            }

            assertFalse(readEntries(output.toByteArray()).containsKey("manifest.json"))
        } finally {
            root.deleteRecursively()
        }
    }

    private fun planOf(vararg files: PlannedCloudFile): CloudBackupPlan = CloudBackupPlan(
        files = files.toList(),
        fileCount = files.size,
        totalBytes = files.sumOf { it.size }
    )

    private fun readEntries(bytes: ByteArray): Map<String, ByteArray> {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { input ->
            while (true) {
                val entry = input.nextEntry ?: break
                entries[entry.name] = input.readBytes()
                input.closeEntry()
            }
        }
        return entries
    }

    private fun createTempDirectory(): File =
        Files.createTempDirectory("blauncher-offline-backup-test").toFile()

    private fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256")
        .digest(bytes)
        .joinToString("") { "%02x".format(it.toInt() and 0xff) }
}
