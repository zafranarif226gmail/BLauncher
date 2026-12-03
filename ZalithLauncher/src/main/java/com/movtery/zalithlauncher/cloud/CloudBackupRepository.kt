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

import android.content.Context
import android.system.Os
import android.util.Base64
import com.movtery.zalithlauncher.BuildConfig
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.path.GamePath
import com.movtery.zalithlauncher.game.path.GamePathManager
import com.movtery.zalithlauncher.path.PathManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okio.BufferedSink
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.OutputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import java.util.concurrent.TimeUnit

internal const val MAX_RELATIVE_PATH_LENGTH = 2048
internal const val MAX_MANIFEST_FILES = 100_000
internal const val MAX_MANIFEST_BYTES = 64L * 1024L * 1024L
private const val MAX_SUMMARY_BYTES = 1024L * 1024L
private const val SIMPLE_UPLOAD_LIMIT_BYTES = 100L * 1024L * 1024L
private const val UPLOAD_SESSION_CHUNK_BYTES = 8L * 1024L * 1024L
private const val DROPBOX_LIST_PAGE_SIZE = 2000

/** Status and transfer counters for the cloud backup screen. */
data class CloudBackupProgress(
    val phase: Phase = Phase.IDLE,
    val completedFiles: Int = 0,
    val totalFiles: Int = 0,
    val completedBytes: Long = 0,
    val totalBytes: Long = 0,
    val currentPath: String? = null,
    val detail: String? = null
) {
    enum class Phase { IDLE, SCANNING, UPLOADING, EXPORTING, RESTORING, COMPLETE, FAILED }
}

data class CloudSnapshotInfo(
    val id: String,
    val createdAt: String,
    val appVersion: String,
    val fileCount: Int,
    val totalBytes: Long
)

data class CloudBackupPlan internal constructor(
    internal val files: List<PlannedCloudFile>,
    val fileCount: Int,
    val totalBytes: Long
)

internal data class PlannedCloudFile(
    val logicalPath: String,
    val file: File,
    val size: Long,
    val lastModified: Long
)

private data class SnapshotFileRow(
    val relativePath: String,
    val storageKey: String,
    val byteSize: Long,
    val sha256: String
)

private data class RestoreTarget(val root: File, val relativePath: String, val file: File)

/**
 * Dropbox App Folder snapshots. A revision is published only after all content-addressed
 * objects and its full manifest have uploaded successfully.
 */
class CloudBackupRepository(private val context: Context) {
    private val transferClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .writeTimeout(0, TimeUnit.MILLISECONDS)
        .retryOnConnectionFailure(true)
        .build()
    private val apiClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val octetStreamMediaType = "application/octet-stream".toMediaType()
    private val _progress = MutableStateFlow(CloudBackupProgress())
    val progress = _progress.asStateFlow()

    fun resetProgress() {
        _progress.value = CloudBackupProgress()
    }

    suspend fun createPlan(): CloudBackupPlan = scanBackupFiles(requireDropboxConfiguration = true)

    /** Scans the same protected backup roots without requiring Dropbox configuration or sign-in. */
    suspend fun createOfflineBackupPlan(): CloudBackupPlan = scanBackupFiles(requireDropboxConfiguration = false)

    private suspend fun scanBackupFiles(requireDropboxConfiguration: Boolean): CloudBackupPlan = withContext(Dispatchers.IO) {
        if (requireDropboxConfiguration) CloudConfig.requireConfigured()
        _progress.value = CloudBackupProgress(
            phase = CloudBackupProgress.Phase.SCANNING,
            detail = context.getString(R.string.cloud_sync_scan_progress)
        )
        try {
            GamePathManager.waitForRefresh()
            val planned = mutableListOf<PlannedCloudFile>()
            val seenFiles = HashSet<String>()
            val roots = backupRoots()
            var totalBytes = 0L

            roots.forEach { (prefix, root) ->
                if (!root.isDirectory) return@forEach
                val canonicalRoot = root.canonicalFile
                root.walkTopDown()
                    .onEnter { directory ->
                        directory == root || !isExcludedDirectory(directory.name)
                    }
                    .onFail { file, failure ->
                        throw IOException("Could not scan a backup directory: ${file.name}", failure)
                    }
                    .forEach fileLoop@ { file ->
                        if (!file.isFile || isExcludedFile(file.name)) return@fileLoop
                        val canonicalFile = runCatching { file.canonicalFile }.getOrNull() ?: return@fileLoop
                        if (!canonicalFile.path.startsWith(canonicalRoot.path + File.separator)) return@fileLoop
                        if (!canonicalFile.canRead()) {
                            throw IOException("A backup file cannot be read. Check storage permissions and try again.")
                        }
                        if (!seenFiles.add(canonicalFile.path)) return@fileLoop

                        val relative = canonicalFile.relativeTo(canonicalRoot).invariantSeparatorsPath
                        val logical = "$prefix/$relative"
                        if (!isSafeRelativePath(logical)) return@fileLoop
                        if (planned.size >= MAX_MANIFEST_FILES) {
                            throw IOException("This backup contains too many files for a safe backup manifest.")
                        }
                        val fileSize = canonicalFile.length()
                        totalBytes = Math.addExact(totalBytes, fileSize)
                        planned += PlannedCloudFile(
                            logicalPath = logical,
                            file = canonicalFile,
                            size = fileSize,
                            lastModified = canonicalFile.lastModified()
                        )
                    }
            }

            if (planned.isEmpty()) throw IOException("No readable launcher or game files were found to back up.")
            CloudBackupPlan(planned, planned.size, totalBytes).also {
                _progress.value = CloudBackupProgress(
                    phase = CloudBackupProgress.Phase.IDLE,
                    totalFiles = it.fileCount,
                    totalBytes = it.totalBytes,
                    detail = "Found ${it.fileCount} files. Review the size before backing up."
                )
            }
        } catch (cancellation: CancellationException) {
            _progress.value = CloudBackupProgress()
            throw cancellation
        } catch (failure: Exception) {
            _progress.value = CloudBackupProgress(
                phase = CloudBackupProgress.Phase.FAILED,
                detail = safeErrorMessage(failure)
            )
            throw failure
        }
    }

    /** Creates a downloadable ZIP backup without using Dropbox or consuming temporary disk space. */
    suspend fun exportOfflineBackup(plan: CloudBackupPlan, output: OutputStream) = withContext(Dispatchers.IO) {
        val transferContext = currentCoroutineContext()
        _progress.value = CloudBackupProgress(
            phase = CloudBackupProgress.Phase.EXPORTING,
            totalFiles = plan.fileCount,
            totalBytes = plan.totalBytes,
            detail = context.getString(R.string.cloud_sync_offline_backup_preparing)
        )
        try {
            OfflineBackupArchiveWriter.write(
                plan = plan,
                appVersion = BuildConfig.VERSION_NAME,
                createdAt = formatTimestamp(System.currentTimeMillis()),
                output = output,
                ensureActive = { transferContext.ensureActive() },
                onProgress = { completedFiles, completedBytes, currentPath ->
                    _progress.value = CloudBackupProgress(
                        phase = CloudBackupProgress.Phase.EXPORTING,
                        completedFiles = completedFiles,
                        totalFiles = plan.fileCount,
                        completedBytes = completedBytes.coerceAtMost(plan.totalBytes),
                        totalBytes = plan.totalBytes,
                        currentPath = currentPath,
                        detail = context.getString(
                            R.string.cloud_sync_offline_backup_progress,
                            completedFiles,
                            plan.fileCount
                        )
                    )
                }
            )
            _progress.value = CloudBackupProgress(
                phase = CloudBackupProgress.Phase.COMPLETE,
                completedFiles = plan.fileCount,
                totalFiles = plan.fileCount,
                completedBytes = plan.totalBytes,
                totalBytes = plan.totalBytes,
                detail = context.getString(R.string.cloud_sync_offline_backup_complete)
            )
        } catch (cancellation: CancellationException) {
            _progress.value = CloudBackupProgress()
            throw cancellation
        } catch (failure: Exception) {
            _progress.value = CloudBackupProgress(
                phase = CloudBackupProgress.Phase.FAILED,
                detail = failure.message?.take(300) ?: context.getString(R.string.cloud_sync_offline_backup_failed)
            )
            throw failure
        }
    }

    suspend fun createSnapshot(plan: CloudBackupPlan): CloudSnapshotInfo {
        CloudConfig.requireConfigured()
        if (CloudAuthManager.state.value.user == null) {
            throw IOException("Sign in with Dropbox before creating a cloud backup.")
        }
        if (plan.files.size != plan.fileCount || plan.files.size > MAX_MANIFEST_FILES) {
            throw IOException("The backup contains too many files for a Dropbox snapshot manifest.")
        }

        val snapshotId = UUID.randomUUID().toString()
        val createdAt = formatTimestamp(System.currentTimeMillis())
        var completedFiles = 0
        var completedBytes = 0L
        val manifestFiles = JSONArray()

        _progress.value = CloudBackupProgress(
            phase = CloudBackupProgress.Phase.UPLOADING,
            totalFiles = plan.fileCount,
            totalBytes = plan.totalBytes,
            detail = "Preparing a versioned Dropbox backup…"
        )

        try {
            ensureDropboxDirectories()
            for (planned in plan.files) {
                val file = planned.file
                if (!file.isFile || file.length() != planned.size || file.lastModified() != planned.lastModified) {
                    throw IOException("A file changed after the backup scan. Close Minecraft and try again.")
                }
                val hash = sha256(file)
                if (file.length() != planned.size || file.lastModified() != planned.lastModified) {
                    throw IOException("A file changed while being checked. Close Minecraft and try again.")
                }
                val storageKey = "${CloudConfig.OBJECTS_DIRECTORY}/$hash"
                val exists = dropboxObjectExists(storageKey, planned.size)
                if (!exists) {
                    uploadFile(storageKey, file) { uploaded ->
                        _progress.value = CloudBackupProgress(
                            phase = CloudBackupProgress.Phase.UPLOADING,
                            completedFiles = completedFiles,
                            totalFiles = plan.fileCount,
                            completedBytes = (completedBytes + uploaded).coerceAtMost(plan.totalBytes),
                            totalBytes = plan.totalBytes,
                            currentPath = planned.logicalPath,
                            detail = "Uploading ${completedFiles + 1} of ${plan.fileCount}"
                        )
                    }
                }
                if (!file.isFile || file.length() != planned.size || file.lastModified() != planned.lastModified) {
                    throw IOException("A file changed during upload. Close Minecraft and retry the backup.")
                }

                manifestFiles.put(
                    JSONObject()
                        .put("relative_path", planned.logicalPath)
                        .put("storage_key", storageKey)
                        .put("byte_size", planned.size)
                        .put("sha256", hash)
                )
                completedFiles++
                completedBytes = Math.addExact(completedBytes, planned.size)
                _progress.value = CloudBackupProgress(
                    phase = CloudBackupProgress.Phase.UPLOADING,
                    completedFiles = completedFiles,
                    totalFiles = plan.fileCount,
                    completedBytes = completedBytes,
                    totalBytes = plan.totalBytes,
                    currentPath = planned.logicalPath,
                    detail = if (exists) "Reusing a file already stored in this Dropbox account" else "File saved"
                )
            }

            val manifest = JSONObject()
                .put("format_version", 1)
                .put("status", "complete")
                .put("id", snapshotId)
                .put("created_at", createdAt)
                .put("app_version", BuildConfig.VERSION_NAME)
                .put("file_count", plan.fileCount)
                .put("total_bytes", plan.totalBytes)
                .put("files", manifestFiles)
            val manifestBytes = manifest.toString().toByteArray(Charsets.UTF_8)
            if (manifestBytes.size.toLong() > MAX_MANIFEST_BYTES) {
                throw IOException("This backup's manifest is too large for a safe restore. Reduce the number of files and retry.")
            }

            // Publish the small summary last. Its presence is the commit marker for a complete revision.
            uploadBytes("${CloudConfig.MANIFESTS_DIRECTORY}/$snapshotId.json", manifestBytes)
            val summary = JSONObject()
                .put("format_version", 1)
                .put("status", "complete")
                .put("id", snapshotId)
                .put("created_at", createdAt)
                .put("app_version", BuildConfig.VERSION_NAME)
                .put("file_count", plan.fileCount)
                .put("total_bytes", plan.totalBytes)
            uploadBytes("${CloudConfig.SNAPSHOTS_DIRECTORY}/$snapshotId.json", summary.toString().toByteArray(Charsets.UTF_8))

            val result = CloudSnapshotInfo(
                id = snapshotId,
                createdAt = createdAt,
                appVersion = BuildConfig.VERSION_NAME,
                fileCount = plan.fileCount,
                totalBytes = plan.totalBytes
            )
            _progress.value = CloudBackupProgress(
                phase = CloudBackupProgress.Phase.COMPLETE,
                completedFiles = plan.fileCount,
                totalFiles = plan.fileCount,
                completedBytes = plan.totalBytes,
                totalBytes = plan.totalBytes,
                detail = "Dropbox backup complete. This snapshot is kept as a separate revision."
            )
            return result
        } catch (cancellation: CancellationException) {
            _progress.value = CloudBackupProgress()
            throw cancellation
        } catch (failure: Exception) {
            _progress.value = _progress.value.copy(
                phase = CloudBackupProgress.Phase.FAILED,
                detail = safeErrorMessage(failure)
            )
            throw failure
        }
    }

    suspend fun listSnapshots(): List<CloudSnapshotInfo> {
        CloudConfig.requireConfigured()
        if (CloudAuthManager.state.value.user == null) return emptyList()

        val entries = try {
            listDropboxFolder(CloudConfig.SNAPSHOTS_DIRECTORY)
        } catch (failure: DropboxHttpException) {
            if (failure.isPathNotFound()) return emptyList()
            throw failure
        }
        val result = mutableListOf<CloudSnapshotInfo>()
        for (entry in entries) {
            if (entry.optString(".tag") != "file") continue
            val name = entry.optString("name")
            if (!name.endsWith(".json")) continue
            val snapshotId = name.removeSuffix(".json")
            if (!UUID_PATTERN.matches(snapshotId)) continue
            val summaryPath = "${CloudConfig.SNAPSHOTS_DIRECTORY}/$name"
            val summary = JSONObject(downloadText(summaryPath, MAX_SUMMARY_BYTES))
            val info = decodeSnapshotInfo(summary)
            if (info.id != snapshotId) {
                throw IOException("A Dropbox backup summary does not match its filename.")
            }
            result += info
        }
        return result.sortedByDescending { it.createdAt }
    }

    /** Restores a selected immutable revision. Returns true when a process restart is required. */
    suspend fun restoreSnapshot(snapshot: CloudSnapshotInfo): Boolean {
        CloudConfig.requireConfigured()
        if (CloudAuthManager.state.value.user == null) {
            throw IOException("Sign in with Dropbox before restoring a cloud backup.")
        }
        if (!UUID_PATTERN.matches(snapshot.id)) throw IOException("The selected Dropbox backup ID is invalid.")
        GamePathManager.waitForRefresh()

        val manifest = JSONObject(
            downloadText("${CloudConfig.MANIFESTS_DIRECTORY}/${snapshot.id}.json", MAX_MANIFEST_BYTES)
        )
        val info = decodeSnapshotInfo(manifest)
        if (manifest.optInt("format_version", -1) != 1 || info != snapshot) {
            throw IOException("The Dropbox backup manifest does not match the selected revision. Nothing was restored.")
        }
        val files = manifest.optJSONArray("files")
            ?: throw IOException("The Dropbox backup manifest has no file list. Nothing was restored.")
        if (files.length() != snapshot.fileCount || files.length() > MAX_MANIFEST_FILES) {
            throw IOException("This snapshot is incomplete or too large to restore safely. Nothing was restored.")
        }
        if (files.length() == 0) throw IOException("This backup has no files to restore.")

        val rows = ArrayList<SnapshotFileRow>(files.length())
        val seenPaths = HashSet<String>()
        var manifestBytes = 0L
        for (index in 0 until files.length()) {
            val item = files.optJSONObject(index)
                ?: throw IOException("The Dropbox backup manifest contains an invalid file entry.")
            val row = SnapshotFileRow(
                relativePath = item.optString("relative_path"),
                storageKey = item.optString("storage_key"),
                byteSize = item.optLong("byte_size", -1L),
                sha256 = item.optString("sha256")
            )
            if (!isSafeRelativePath(row.relativePath) || !seenPaths.add(row.relativePath)) {
                throw IOException("The backup manifest contains an unsafe or duplicate file path.")
            }
            val expectedKey = "${CloudConfig.OBJECTS_DIRECTORY}/${row.sha256}"
            if (row.byteSize < 0L || row.storageKey != expectedKey || !SHA256_PATTERN.matches(row.sha256)) {
                throw IOException("The backup manifest contains an invalid object reference.")
            }
            manifestBytes = try {
                Math.addExact(manifestBytes, row.byteSize)
            } catch (_: ArithmeticException) {
                throw IOException("The backup manifest has an invalid total size.")
            }
            rows += row
        }
        if (manifestBytes != snapshot.totalBytes) {
            throw IOException("The backup manifest size does not match this revision. Nothing was restored.")
        }

        // Resolve and validate every destination before downloading or overwriting anything.
        val resolved = rows.map { row -> resolveRestoreTarget(row.relativePath) to row }
        val hasSettings = resolved.any { (target, _) -> isMmkvRestoreTarget(target) }
        if (hasSettings) CloudPendingRestore.begin(context)

        var completedFiles = 0
        var completedBytes = 0L
        _progress.value = CloudBackupProgress(
            phase = CloudBackupProgress.Phase.RESTORING,
            totalFiles = resolved.size,
            totalBytes = snapshot.totalBytes,
            detail = "Restoring ${resolved.size} files. Existing files may be replaced; files absent from the snapshot are left alone."
        )

        try {
            for ((target, row) in resolved) {
                val isSettingsFile = isMmkvRestoreTarget(target)
                val destination = if (isSettingsFile) {
                    CloudPendingRestore.stagedMmkvFile(context, target.relativePath)
                        ?: throw IOException("The launcher settings restore path is invalid.")
                } else {
                    target.file
                }
                downloadAndVerify(
                    storageKey = row.storageKey,
                    target = destination,
                    expectedSize = row.byteSize,
                    expectedSha256 = row.sha256
                )
                completedFiles++
                completedBytes = Math.addExact(completedBytes, row.byteSize)
                _progress.value = CloudBackupProgress(
                    phase = CloudBackupProgress.Phase.RESTORING,
                    completedFiles = completedFiles,
                    totalFiles = resolved.size,
                    completedBytes = completedBytes,
                    totalBytes = snapshot.totalBytes,
                    currentPath = row.relativePath,
                    detail = "Restoring $completedFiles of ${resolved.size}"
                )
            }
            if (hasSettings) CloudPendingRestore.markReady(context)
            _progress.value = CloudBackupProgress(
                phase = CloudBackupProgress.Phase.COMPLETE,
                completedFiles = resolved.size,
                totalFiles = resolved.size,
                completedBytes = snapshot.totalBytes,
                totalBytes = snapshot.totalBytes,
                detail = if (hasSettings) {
                    "Restore complete. The app must restart to apply launcher settings."
                } else {
                    "Restore complete. Existing files absent from this snapshot were not deleted."
                }
            )
            return hasSettings
        } catch (cancellation: CancellationException) {
            if (hasSettings && !CloudPendingRestore.hasPendingRestore(context)) {
                CloudPendingRestore.discard(context)
            }
            _progress.value = CloudBackupProgress()
            throw cancellation
        } catch (failure: Exception) {
            if (hasSettings && !CloudPendingRestore.hasPendingRestore(context)) {
                CloudPendingRestore.discard(context)
            }
            _progress.value = _progress.value.copy(
                phase = CloudBackupProgress.Phase.FAILED,
                detail = safeErrorMessage(failure)
            )
            throw failure
        }
    }

    private fun decodeSnapshotInfo(json: JSONObject): CloudSnapshotInfo {
        if (json.optInt("format_version", -1) != 1 || json.optString("status") != "complete") {
            throw IOException("The Dropbox backup summary is not a complete supported revision.")
        }
        val id = json.optString("id")
        if (!UUID_PATTERN.matches(id)) throw IOException("The Dropbox backup summary has an invalid ID.")
        val createdAt = json.optString("created_at")
        val appVersion = json.optString("app_version")
        val fileCount = json.optInt("file_count", -1)
        val totalBytes = json.optLong("total_bytes", -1L)
        if (createdAt.isBlank() || createdAt.length > 64 || fileCount !in 1..MAX_MANIFEST_FILES || totalBytes < 0L) {
            throw IOException("The Dropbox backup summary contains invalid size or date metadata.")
        }
        return CloudSnapshotInfo(id, createdAt, appVersion, fileCount, totalBytes)
    }

    private suspend fun ensureDropboxDirectories() {
        ensureDropboxFolder(CloudConfig.APP_FOLDER_ROOT)
        ensureDropboxFolder(CloudConfig.SNAPSHOTS_DIRECTORY)
        ensureDropboxFolder(CloudConfig.MANIFESTS_DIRECTORY)
        ensureDropboxFolder(CloudConfig.OBJECTS_DIRECTORY)
    }

    private suspend fun ensureDropboxFolder(path: String) {
        try {
            apiRequest(
                "/2/files/create_folder_v2",
                JSONObject().put("path", path).put("autorename", false)
            )
        } catch (failure: DropboxHttpException) {
            if (!failure.isPathConflict()) throw failure
            val metadata = getDropboxMetadata(path)
            if (metadata.optString(".tag") != "folder") {
                throw IOException("A Dropbox path needed for backups exists but is not a folder.")
            }
        }
    }

    private suspend fun dropboxObjectExists(path: String, expectedSize: Long): Boolean {
        val metadata = try {
            getDropboxMetadata(path)
        } catch (failure: DropboxHttpException) {
            if (failure.isPathNotFound()) return false
            throw failure
        }
        if (metadata.optString(".tag") != "file" || metadata.optLong("size", -1L) != expectedSize) {
            throw IOException("A content-addressed Dropbox object has unexpected metadata.")
        }
        return true
    }

    private suspend fun getDropboxMetadata(path: String): JSONObject =
        apiRequest("/2/files/get_metadata", JSONObject().put("path", path))

    private suspend fun apiRequest(path: String, payload: JSONObject): JSONObject {
        val token = CloudAuthManager.validAccessToken()
        return withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url(CloudConfig.apiEndpoint(path))
                .header("Authorization", "Bearer $token")
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            apiClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) throw responseException(response.code, body)
                if (body.isBlank()) JSONObject() else JSONObject(body)
            }
        }
    }

    private suspend fun listDropboxFolder(path: String): List<JSONObject> {
        val allEntries = mutableListOf<JSONObject>()
        var page = apiRequest(
            "/2/files/list_folder",
            JSONObject()
                .put("path", path)
                .put("recursive", false)
                .put("include_deleted", false)
                .put("include_has_explicit_shared_members", false)
                .put("include_mounted_folders", false)
                .put("limit", DROPBOX_LIST_PAGE_SIZE)
        )
        while (true) {
            val entries = page.optJSONArray("entries")
                ?: throw IOException("Dropbox returned an invalid folder listing.")
            for (index in 0 until entries.length()) {
                val entry = entries.optJSONObject(index)
                    ?: throw IOException("Dropbox returned an invalid folder entry.")
                allEntries += entry
            }
            if (!page.optBoolean("has_more", false)) break
            val cursor = page.optString("cursor")
            if (cursor.isBlank()) throw IOException("Dropbox did not return a folder-listing cursor.")
            page = apiRequest("/2/files/list_folder/continue", JSONObject().put("cursor", cursor))
        }
        return allEntries
    }

    private suspend fun uploadBytes(path: String, bytes: ByteArray) {
        if (bytes.size.toLong() > MAX_MANIFEST_BYTES) throw IOException("The Dropbox manifest is too large.")
        val token = CloudAuthManager.validAccessToken()
        val request = Request.Builder()
            .url(CloudConfig.contentEndpoint("/2/files/upload"))
            .header("Authorization", "Bearer $token")
            .header("Content-Type", "application/octet-stream")
            .header("Dropbox-API-Arg", uploadCommit(path).toString())
            .post(bytes.toRequestBody(octetStreamMediaType))
            .build()
        withContext(Dispatchers.IO) {
            transferClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) throw responseException(response.code, body)
            }
        }
    }

    private suspend fun uploadFile(path: String, file: File, onBytesWritten: (Long) -> Unit) {
        try {
            if (file.length() <= SIMPLE_UPLOAD_LIMIT_BYTES) {
                val token = CloudAuthManager.validAccessToken()
                val request = Request.Builder()
                    .url(CloudConfig.contentEndpoint("/2/files/upload"))
                    .header("Authorization", "Bearer $token")
                    .header("Content-Type", "application/octet-stream")
                    .header("Dropbox-API-Arg", uploadCommit(path).toString())
                    .post(FileRangeRequestBody(file, 0L, file.length(), onBytesWritten))
                    .build()
                withContext(Dispatchers.IO) {
                    transferClient.newCall(request).execute().use { response ->
                        val body = response.body?.string().orEmpty()
                        if (!response.isSuccessful) throw responseException(response.code, body)
                    }
                }
            } else {
                uploadWithSession(path, file, onBytesWritten)
            }
        } catch (failure: DropboxHttpException) {
            if (!failure.isPathConflict()) throw failure
            if (!dropboxObjectExists(path, file.length())) throw failure
            onBytesWritten(file.length())
        }
    }

    private suspend fun uploadWithSession(path: String, file: File, onBytesWritten: (Long) -> Unit) {
        val firstLength = minOf(UPLOAD_SESSION_CHUNK_BYTES, file.length())
        val startToken = CloudAuthManager.validAccessToken()
        val startRequest = Request.Builder()
            .url(CloudConfig.contentEndpoint("/2/files/upload_session/start"))
            .header("Authorization", "Bearer $startToken")
            .header("Content-Type", "application/octet-stream")
            .header("Dropbox-API-Arg", JSONObject().put("close", false).toString())
            .post(FileRangeRequestBody(file, 0L, firstLength, onBytesWritten))
            .build()
        val sessionId = withContext(Dispatchers.IO) {
            transferClient.newCall(startRequest).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) throw responseException(response.code, body)
                JSONObject(body).optString("session_id").takeIf(String::isNotBlank)
                    ?: throw IOException("Dropbox did not return an upload-session ID.")
            }
        }

        var offset = firstLength
        while (file.length() - offset > UPLOAD_SESSION_CHUNK_BYTES) {
            val chunkLength = minOf(UPLOAD_SESSION_CHUNK_BYTES, file.length() - offset)
            val token = CloudAuthManager.validAccessToken()
            val cursor = JSONObject().put("session_id", sessionId).put("offset", offset)
            val appendArgs = JSONObject().put("cursor", cursor).put("close", false)
            val request = Request.Builder()
                .url(CloudConfig.contentEndpoint("/2/files/upload_session/append_v2"))
                .header("Authorization", "Bearer $token")
                .header("Content-Type", "application/octet-stream")
                .header("Dropbox-API-Arg", appendArgs.toString())
                .post(FileRangeRequestBody(file, offset, chunkLength) { written -> onBytesWritten(offset + written) })
                .build()
            withContext(Dispatchers.IO) {
                transferClient.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) throw responseException(response.code, body)
                }
            }
            offset += chunkLength
        }

        val finalLength = file.length() - offset
        val finishToken = CloudAuthManager.validAccessToken()
        val finishArgs = JSONObject()
            .put("cursor", JSONObject().put("session_id", sessionId).put("offset", offset))
            .put("commit", uploadCommit(path))
        val finishRequest = Request.Builder()
            .url(CloudConfig.contentEndpoint("/2/files/upload_session/finish"))
            .header("Authorization", "Bearer $finishToken")
            .header("Content-Type", "application/octet-stream")
            .header("Dropbox-API-Arg", finishArgs.toString())
            .post(FileRangeRequestBody(file, offset, finalLength) { written -> onBytesWritten(offset + written) })
            .build()
        withContext(Dispatchers.IO) {
            transferClient.newCall(finishRequest).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) throw responseException(response.code, body)
            }
        }
        onBytesWritten(file.length())
    }

    private fun uploadCommit(path: String): JSONObject = JSONObject()
        .put("path", path)
        .put("mode", "add")
        .put("autorename", false)
        .put("mute", true)

    private suspend fun downloadText(path: String, maxBytes: Long): String {
        val token = CloudAuthManager.validAccessToken()
        val args = JSONObject().put("path", path).toString()
        val request = Request.Builder()
            .url(CloudConfig.contentEndpoint("/2/files/download"))
            .header("Authorization", "Bearer $token")
            .header("Dropbox-API-Arg", args)
            .post(ByteArray(0).toRequestBody(null))
            .build()
        return withContext(Dispatchers.IO) {
            transferClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw responseException(response.code, response.body?.string().orEmpty())
                val body = response.body ?: throw IOException("Dropbox returned an empty manifest.")
                if (body.contentLength() > maxBytes) throw IOException("A Dropbox backup manifest exceeded the safe size limit.")
                val output = ByteArrayOutputStream()
                body.byteStream().use { input ->
                    val buffer = ByteArray(16 * 1024)
                    var total = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        total += read
                        if (total > maxBytes) throw IOException("A Dropbox backup manifest exceeded the safe size limit.")
                        output.write(buffer, 0, read)
                    }
                }
                String(output.toByteArray(), Charsets.UTF_8)
            }
        }
    }

    private suspend fun downloadAndVerify(
        storageKey: String,
        target: File,
        expectedSize: Long,
        expectedSha256: String
    ) = withContext(Dispatchers.IO) {
        val token = CloudAuthManager.validAccessToken()
        val parent = target.parentFile ?: throw IOException("Invalid restore destination.")
        if (!parent.mkdirs() && !parent.isDirectory) throw IOException("Could not create a restore directory.")
        val temp = File(parent, ".${target.name}.${UUID.randomUUID()}.part")
        try {
            val request = Request.Builder()
                .url(CloudConfig.contentEndpoint("/2/files/download"))
                .header("Authorization", "Bearer $token")
                .header("Dropbox-API-Arg", JSONObject().put("path", storageKey).toString())
                .post(ByteArray(0).toRequestBody(null))
                .build()
            transferClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw responseException(response.code, response.body?.string().orEmpty())
                val input = response.body?.byteStream() ?: throw IOException("Dropbox returned an empty file.")
                val digest = MessageDigest.getInstance("SHA-256")
                var bytes = 0L
                input.use { source ->
                    temp.outputStream().buffered().use { output ->
                        val buffer = ByteArray(128 * 1024)
                        while (true) {
                            val read = source.read(buffer)
                            if (read < 0) break
                            if (bytes > expectedSize - read) {
                                throw IOException("Downloaded file exceeded the size in its backup manifest.")
                            }
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            bytes += read
                        }
                    }
                }
                if (bytes != expectedSize) throw IOException("Downloaded file size did not match its backup manifest.")
                val actualHash = digest.digest().joinToString("") { "%02x".format(it) }
                if (!actualHash.equals(expectedSha256, ignoreCase = true)) {
                    throw IOException("Downloaded file failed its SHA-256 integrity check.")
                }
            }
            replaceFile(temp, target)
        } finally {
            if (temp.exists()) temp.delete()
        }
    }

    private fun replaceFile(temp: File, target: File) {
        try {
            Os.rename(temp.absolutePath, target.absolutePath)
            return
        } catch (_: Exception) {
            // Fall back below for unusual filesystems that do not support same-directory rename.
        }
        val backup = File(target.parentFile, ".${target.name}.${UUID.randomUUID()}.bak")
        val hadTarget = target.exists()
        if (hadTarget && !target.renameTo(backup)) throw IOException("Could not stage the existing restore destination.")
        if (!temp.renameTo(target)) {
            if (hadTarget) backup.renameTo(target)
            throw IOException("Could not move the restored file into place.")
        }
        if (backup.exists()) backup.delete()
    }

    private fun formatTimestamp(epochMillis: Long): String = SimpleDateFormat(
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        Locale.US
    ).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(Date(epochMillis))

    private fun responseException(statusCode: Int, body: String): DropboxHttpException {
        val json = runCatching { JSONObject(body) }.getOrNull()
        val error = json?.optJSONObject("error")
        val nestedPath = error?.optJSONObject("path")?.optString(".tag")
        val summary = json?.optString("error_summary")?.takeIf(String::isNotBlank)
            ?: if (!nestedPath.isNullOrBlank()) "path/$nestedPath" else error?.optString(".tag").orEmpty()
        val message = summary.takeIf(String::isNotBlank)
            ?: "Dropbox request failed (HTTP $statusCode)."
        return DropboxHttpException(statusCode, summary, message.take(300))
    }

    private class DropboxHttpException(
        val statusCode: Int,
        val errorSummary: String,
        message: String
    ) : IOException(message) {
        fun isPathNotFound(): Boolean = statusCode == 409 && errorSummary.startsWith("path/not_found")
        fun isPathConflict(): Boolean = statusCode == 409 && errorSummary.startsWith("path/conflict")
    }

    private fun safeErrorMessage(error: Throwable): String =
        error.message?.take(300) ?: "Dropbox backup failed. Check your connection and try again."

    private class FileRangeRequestBody(
        private val file: File,
        private val start: Long,
        private val length: Long,
        private val onBytesWritten: (Long) -> Unit = {}
    ) : RequestBody() {
        override fun contentType() = "application/octet-stream".toMediaType()
        override fun contentLength(): Long = length

        override fun writeTo(sink: BufferedSink) {
            FileInputStream(file).use { input ->
                input.channel.position(start)
                var written = 0L
                val buffer = ByteArray(128 * 1024)
                while (written < length) {
                    val read = input.read(buffer, 0, minOf(buffer.size.toLong(), length - written).toInt())
                    if (read < 0) throw IOException("File ended during Dropbox upload.")
                    sink.write(buffer, 0, read)
                    written += read
                    onBytesWritten(written)
                }
            }
        }
    }

    private fun backupRoots(): List<Pair<String, File>> {
        val result = mutableListOf<Pair<String, File>>()
        result += "launcher" to PathManager.DIR_FILES_PRIVATE
        // MMKV.initialize(context) uses context.filesDir/mmkv, separate from PathManager's app_files dir.
        result += "launcher_mmkv" to File(context.filesDir, "mmkv")
        PathManager.DIR_RUNTIME_MOD?.let { result += "launcher_runtime_mod" to it }

        val gamePaths = GamePathManager.gamePathData.value.toMutableList()
        if (gamePaths.none { it.id == GamePathManager.DEFAULT_ID }) {
            gamePaths += GamePath(GamePathManager.DEFAULT_ID, "", GamePathManager.getDefaultPath())
        }
        gamePaths.forEach { path ->
            val encodedId = Base64.encodeToString(
                path.id.toByteArray(Charsets.UTF_8),
                Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP
            )
            val encodedTitle = Base64.encodeToString(
                "title:${path.title}".toByteArray(Charsets.UTF_8),
                Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP
            )
            result += "game/v2/$encodedId/$encodedTitle" to File(path.path)
        }
        result += "controls" to PathManager.DIR_CONTROL_LAYOUTS

        val uniqueRoots = HashSet<String>()
        return result.filter { (_, file) ->
            if (!file.isDirectory) false
            else runCatching { uniqueRoots.add(file.canonicalPath) }.getOrDefault(false)
        }
    }

    private fun isExcludedDirectory(name: String): Boolean = name.lowercase() in EXCLUDED_DIRECTORY_NAMES

    private fun isExcludedFile(name: String): Boolean {
        val normalized = name.lowercase()
        return normalized in EXCLUDED_FILE_NAMES ||
                normalized == ".env" || normalized.startsWith(".env.") ||
                normalized.endsWith(".log") || normalized.endsWith(".jks") ||
                normalized.endsWith(".keystore") || normalized.endsWith(".pem") ||
                normalized.endsWith(".key") || normalized.endsWith(".p8") ||
                normalized.endsWith(".p12") || normalized.endsWith(".pfx") ||
                normalized.endsWith(".tmp") || normalized.endsWith(".part")
    }

    private fun isSafeRelativePath(path: String): Boolean {
        if (path.isBlank() || path.length > MAX_RELATIVE_PATH_LENGTH || path.startsWith('/') || path.contains('\\')) return false
        val segments = path.split('/')
        return segments.none { it.isBlank() || it == "." || it == ".." }
    }

    private fun resolveRestoreTarget(logicalPath: String): RestoreTarget {
        if (!isSafeRelativePath(logicalPath)) throw IOException("A backup path is invalid.")
        val segments = logicalPath.split('/')
        val root: File
        val relative: String
        when (segments.firstOrNull()) {
            "launcher" -> {
                if (segments.size < 2) throw IOException("A launcher backup path is invalid.")
                root = PathManager.DIR_FILES_PRIVATE
                relative = segments.drop(1).joinToString("/")
            }
            "launcher_mmkv" -> {
                if (segments.size < 2) throw IOException("A launcher settings backup path is invalid.")
                root = context.filesDir
                relative = "mmkv/${segments.drop(1).joinToString("/")}"
            }
            "launcher_runtime_mod" -> {
                if (segments.size < 2) throw IOException("A runtime-mod backup path is invalid.")
                root = PathManager.DIR_RUNTIME_MOD ?: context.getDir("runtime_mod", Context.MODE_PRIVATE)
                relative = segments.drop(1).joinToString("/")
            }
            "controls" -> {
                if (segments.size < 2) throw IOException("A controls backup path is invalid.")
                root = PathManager.DIR_CONTROL_LAYOUTS
                relative = segments.drop(1).joinToString("/")
            }
            "game" -> {
                val versionedPaths = segments.getOrNull(1) == "v2"
                val idIndex = if (versionedPaths) 2 else 1
                val relativeStart = if (versionedPaths) 4 else 2
                if (segments.size <= relativeStart) throw IOException("A game backup path is invalid.")
                val id = decodePathSegment(segments[idIndex], "game backup directory ID")
                val savedTitle = if (versionedPaths) {
                    decodePathSegment(segments[3], "game backup directory title")
                        .takeIf { it.startsWith("title:") }
                        ?.removePrefix("title:")
                        ?: throw IOException("A game backup directory title is invalid.")
                } else null
                val configuredPaths = GamePathManager.gamePathData.value
                val gamePath = configuredPaths.firstOrNull { it.id == id }
                    ?: if (id == GamePathManager.DEFAULT_ID) {
                        GamePath(GamePathManager.DEFAULT_ID, "", GamePathManager.getDefaultPath())
                    } else if (savedTitle != null) {
                        val titleMatches = configuredPaths.filter {
                            it.id != GamePathManager.DEFAULT_ID && it.title == savedTitle
                        }
                        when (titleMatches.size) {
                            1 -> titleMatches.single()
                            0 -> throw IOException("This backup uses a custom game directory titled '$savedTitle'. Add a custom game directory with the same title in BLauncher, then retry.")
                            else -> throw IOException("More than one custom game directory is titled '$savedTitle'. Rename them so this backup can identify the correct folder.")
                        }
                    } else {
                        throw IOException("This backup uses a custom game directory that is not set up on this device. Add that directory in BLauncher, then retry.")
                    }
                root = File(gamePath.path)
                relative = segments.drop(relativeStart).joinToString("/")
            }
            else -> throw IOException("A backup path has an unknown root.")
        }
        if (!isSafeRelativePath(relative)) throw IOException("A backup path is invalid.")
        return RestoreTarget(root, relative, safeFile(root, relative))
    }

    private fun decodePathSegment(value: String, description: String): String = runCatching {
        String(Base64.decode(value, Base64.URL_SAFE or Base64.NO_WRAP), Charsets.UTF_8)
    }.getOrElse {
        throw IOException("A $description is invalid.")
    }

    private fun isMmkvRestoreTarget(target: RestoreTarget): Boolean =
        target.root.canonicalFile == context.filesDir.canonicalFile &&
                target.relativePath.startsWith("mmkv/")

    private fun safeFile(root: File, relativePath: String): File {
        if (!isSafeRelativePath(relativePath)) throw IOException("A restore path is invalid.")
        val canonicalRoot = root.canonicalFile
        val target = File(canonicalRoot, relativePath).canonicalFile
        if (!target.path.startsWith(canonicalRoot.path + File.separator)) {
            throw IOException("A restore path escaped its selected data directory.")
        }
        if (relativePath.split('/').any { isExcludedDirectory(it) } || isExcludedFile(target.name)) {
            throw IOException("A protected or temporary file cannot be restored from cloud storage.")
        }
        return target
    }

    private suspend fun sha256(file: File): String = withContext(Dispatchers.IO) {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buffer = ByteArray(128 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    }

    private companion object {
        val UUID_PATTERN = Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[1-5][0-9a-fA-F]{3}-[89abAB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}")
        val SHA256_PATTERN = Regex("[0-9a-f]{64}")

        val EXCLUDED_DIRECTORY_NAMES = setOf(
            "cache", "caches", ".cache", "temp", "tmp", ".temp", ".tmp", "logs", "crash-reports", ".git", "lost+found"
        )
        val EXCLUDED_FILE_NAMES = setOf(
            "launcher_accounts.json", "launcher_profiles.json", "accounts.json", "accounts.dat",
            "credentials.json", "client_secret.json", "service-account.json",
            "dropbox.json", "dropbox_auth.json", "dropbox_tokens.json", "dropbox_credentials.json",
            "secrets.json", "tokens.json", "token.json", "access_token.json", "refresh_token.json",
            "oauth.json", "id_rsa", "id_ed25519", "id_ecdsa"
        )
    }
}
