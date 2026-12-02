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

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.movtery.zalithlauncher.utils.GSON
import java.io.BufferedOutputStream
import java.io.FileInputStream
import java.io.IOException
import java.io.OutputStream
import java.security.MessageDigest
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Writes a self-contained, integrity-checked ZIP without requiring Dropbox or temporary disk space. */
internal object OfflineBackupArchiveWriter {
    private const val MANIFEST_ENTRY = "manifest.json"

    fun write(
        plan: CloudBackupPlan,
        appVersion: String,
        createdAt: String,
        output: OutputStream,
        ensureActive: () -> Unit = {},
        onProgress: (completedFiles: Int, completedBytes: Long, currentPath: String?) -> Unit = { _, _, _ -> }
    ) {
        ZipOutputStream(BufferedOutputStream(output)).use { archive ->
            if (plan.files.isEmpty() || plan.files.size != plan.fileCount || plan.fileCount > MAX_MANIFEST_FILES) {
                throw IOException("The offline backup plan is empty or too large to archive safely.")
            }

            val plannedTotal = try {
                plan.files.fold(0L) { total, file -> Math.addExact(total, file.size) }
            } catch (_: ArithmeticException) {
                throw IOException("The offline backup size is too large to archive safely.")
            }
            if (plannedTotal != plan.totalBytes || plan.files.any { it.size < 0L }) {
                throw IOException("The offline backup plan has an invalid total size.")
            }

            archive.setLevel(Deflater.BEST_SPEED)
            val manifestFiles = JsonArray()
            val buffer = ByteArray(128 * 1024)
            var completedFiles = 0
            var completedBytes = 0L

            for (planned in plan.files) {
                ensureActive()
                if (!isSafeArchivePath(planned.logicalPath)) {
                    throw IOException("A backup file path is invalid.")
                }
                assertFileUnchanged(planned)

                archive.putNextEntry(
                    ZipEntry(planned.logicalPath).apply {
                        time = planned.lastModified
                    }
                )
                val digest = MessageDigest.getInstance("SHA-256")
                var bytesWritten = 0L
                FileInputStream(planned.file).use { input ->
                    while (true) {
                        ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        if (read.toLong() > planned.size - bytesWritten) {
                            throw IOException("A file grew after the backup scan. Close Minecraft and try again.")
                        }
                        digest.update(buffer, 0, read)
                        archive.write(buffer, 0, read)
                        bytesWritten += read
                        onProgress(completedFiles, completedBytes + bytesWritten, planned.logicalPath)
                    }
                }
                archive.closeEntry()
                if (bytesWritten != planned.size) {
                    throw IOException("A file changed after the backup scan. Close Minecraft and try again.")
                }
                assertFileUnchanged(planned)

                val sha256 = digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
                manifestFiles.add(
                    JsonObject().apply {
                        addProperty("relative_path", planned.logicalPath)
                        addProperty("byte_size", bytesWritten)
                        addProperty("sha256", sha256)
                    }
                )
                completedFiles++
                completedBytes = Math.addExact(completedBytes, bytesWritten)
                onProgress(completedFiles, completedBytes, planned.logicalPath)
            }

            val manifest = JsonObject().apply {
                addProperty("format", "blauncher-offline-backup")
                addProperty("format_version", 1)
                addProperty("status", "complete")
                addProperty("created_at", createdAt)
                addProperty("app_version", appVersion)
                addProperty("file_count", completedFiles)
                addProperty("total_bytes", completedBytes)
                add("files", manifestFiles)
            }
            val manifestBytes = GSON.toJson(manifest).toByteArray(Charsets.UTF_8)
            if (manifestBytes.size.toLong() > MAX_MANIFEST_BYTES) {
                throw IOException("The offline backup manifest is too large to verify safely.")
            }
            ensureActive()
            archive.putNextEntry(ZipEntry(MANIFEST_ENTRY))
            archive.write(manifestBytes)
            archive.closeEntry()
        }
    }

    private fun assertFileUnchanged(planned: PlannedCloudFile) {
        if (!planned.file.isFile || planned.file.length() != planned.size || planned.file.lastModified() != planned.lastModified) {
            throw IOException("A file changed after the backup scan. Close Minecraft and try again.")
        }
    }

    private fun isSafeArchivePath(path: String): Boolean {
        if (path.isBlank() || path.length > MAX_RELATIVE_PATH_LENGTH || path.startsWith('/') || path.contains('\\')) {
            return false
        }
        return path.split('/').none { it.isBlank() || it == "." || it == ".." }
    }
}
