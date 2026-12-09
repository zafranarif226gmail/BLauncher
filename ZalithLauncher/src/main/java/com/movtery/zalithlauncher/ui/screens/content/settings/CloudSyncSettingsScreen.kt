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

package com.movtery.zalithlauncher.ui.screens.content.settings

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jakewharton.processphoenix.ProcessPhoenix
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.cloud.CloudAuthManager
import com.movtery.zalithlauncher.cloud.CloudBackupPlan
import com.movtery.zalithlauncher.cloud.CloudBackupProgress
import com.movtery.zalithlauncher.cloud.CloudBackupRepository
import com.movtery.zalithlauncher.cloud.CloudConfig
import com.movtery.zalithlauncher.cloud.CloudSnapshotInfo
import com.movtery.zalithlauncher.game.version.installed.VersionsManager
import com.movtery.zalithlauncher.ui.base.BaseScreen
import com.movtery.zalithlauncher.ui.screens.NestedNavKey
import com.movtery.zalithlauncher.ui.screens.NormalNavKey
import com.movtery.zalithlauncher.ui.screens.TitledNavKey
import com.movtery.zalithlauncher.utils.file.formatFileSize
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Date
import java.util.Locale

@Composable
fun CloudSyncSettingsScreen(
    key: NestedNavKey.Settings,
    settingsScreenKey: TitledNavKey?,
    mainScreenKey: TitledNavKey?
) {
    val context = LocalContext.current
    val repository = remember(context) { CloudBackupRepository(context.applicationContext) }
    val authState by CloudAuthManager.state.collectAsStateWithLifecycle()
    val progress by repository.progress.collectAsStateWithLifecycle()
    val signedInUser = authState.user
    val scope = rememberCoroutineScope()

    var snapshots by remember { mutableStateOf<List<CloudSnapshotInfo>>(emptyList()) }
    var refreshing by remember { mutableStateOf(false) }
    var backupPlan by remember { mutableStateOf<CloudBackupPlan?>(null) }
    var backupConfirmation by remember { mutableStateOf(false) }
    var restoreConfirmation by remember { mutableStateOf<CloudSnapshotInfo?>(null) }
    var offlineBackupConfirmation by remember { mutableStateOf(false) }
    var localMessage by remember { mutableStateOf<String?>(null) }
    var restartRequired by remember { mutableStateOf(false) }

    val offlineBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            localMessage = null
            repository.resetProgress()
            scope.launch {
                try {
                    val plan = repository.createOfflineBackupPlan()
                    val output = withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri, "w")
                    } ?: throw IOException(context.getString(R.string.cloud_sync_offline_backup_open_failed))
                    repository.exportOfflineBackup(plan, output)
                    localMessage = null
                } catch (cancellation: CancellationException) {
                    deletePartialBackupDocument(context, uri)
                    repository.resetProgress()
                    throw cancellation
                } catch (failure: Exception) {
                    deletePartialBackupDocument(context, uri)
                    localMessage = failure.message ?: context.getString(R.string.cloud_sync_offline_backup_failed)
                }
            }
        }
    }

    val operationRunning = progress.phase == CloudBackupProgress.Phase.SCANNING ||
            progress.phase == CloudBackupProgress.Phase.UPLOADING ||
            progress.phase == CloudBackupProgress.Phase.EXPORTING ||
            progress.phase == CloudBackupProgress.Phase.RESTORING

    suspend fun refreshSnapshots() {
        if (!CloudConfig.isConfigured || authState.user == null) {
            snapshots = emptyList()
            return
        }
        refreshing = true
        try {
            snapshots = repository.listSnapshots()
            localMessage = null
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (failure: Exception) {
            localMessage = failure.message ?: "Could not load cloud backup revisions."
        } finally {
            refreshing = false
        }
    }

    LaunchedEffect(authState.user?.id, CloudConfig.isConfigured) {
        refreshSnapshots()
    }

    BaseScreen(
        Triple(key, mainScreenKey, false),
        Triple(NormalNavKey.Settings.CloudSync, settingsScreenKey, false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(stringResource(R.string.cloud_sync_title), style = MaterialTheme.typography.headlineSmall)
            Text(stringResource(R.string.cloud_sync_description), style = MaterialTheme.typography.bodyMedium)
            Text(stringResource(R.string.cloud_sync_privacy_note), style = MaterialTheme.typography.bodySmall)

            if (!CloudConfig.isConfigured) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.cloud_sync_not_configured),
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            } else if (signedInUser == null) {
                Button(
                    onClick = {
                        localMessage = null
                        runCatching { CloudAuthManager.startDropboxSignIn(context) }
                            .onFailure { localMessage = it.message ?: "Could not start Dropbox sign-in." }
                    },
                    enabled = !authState.busy && !operationRunning
                ) {
                    Text(stringResource(R.string.cloud_sync_sign_in_dropbox))
                }
            } else {
                Text(
                    stringResource(R.string.cloud_sync_signed_in_as, signedInUser.email ?: signedInUser.displayName ?: signedInUser.id),
                    style = MaterialTheme.typography.titleMedium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            localMessage = null
                            scope.launch {
                                try {
                                    backupPlan = repository.createPlan()
                                    backupConfirmation = true
                                } catch (cancellation: CancellationException) {
                                    repository.resetProgress()
                                    throw cancellation
                                } catch (failure: Exception) {
                                    repository.resetProgress()
                                    localMessage = failure.message ?: "Could not scan local files."
                                }
                            }
                        },
                        enabled = !operationRunning && !refreshing && !restartRequired
                    ) {
                        Text(stringResource(R.string.cloud_sync_backup_now))
                    }
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                try {
                                    CloudAuthManager.signOut()
                                    localMessage = null
                                } catch (cancellation: CancellationException) {
                                    throw cancellation
                                } catch (failure: Exception) {
                                    localMessage = failure.message ?: "Signed out on this device; server logout could not be confirmed."
                                }
                                snapshots = emptyList()
                            }
                        },
                        enabled = !operationRunning
                    ) {
                        Text(stringResource(R.string.cloud_sync_sign_out))
                    }
                }
            }

            OutlinedButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    localMessage = null
                    offlineBackupConfirmation = true
                },
                enabled = !operationRunning && !refreshing && !restartRequired && !authState.busy
            ) {
                Text(stringResource(R.string.cloud_sync_offline_backup_button))
            }
            Text(
                stringResource(R.string.cloud_sync_offline_backup_description),
                style = MaterialTheme.typography.bodySmall
            )

            authState.message?.let { message ->
                Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }
            localMessage?.let { message ->
                Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }

            if (operationRunning) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                progress.detail?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                if (progress.totalFiles > 0) {
                    Text(
                        stringResource(
                            R.string.cloud_sync_progress_files,
                            progress.completedFiles,
                            progress.totalFiles
                        ),
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "${formatFileSize(progress.completedBytes)} / ${formatFileSize(progress.totalBytes)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            } else if (progress.phase == CloudBackupProgress.Phase.COMPLETE) {
                progress.detail?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            } else if (progress.phase == CloudBackupProgress.Phase.FAILED && localMessage == null) {
                progress.detail?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
            }

            if (restartRequired) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            progress.detail.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Button(onClick = { ProcessPhoenix.triggerRebirth(context) }) {
                            Text(stringResource(R.string.cloud_sync_restart_now))
                        }
                    }
                }
            }

            if (authState.user != null && CloudConfig.isConfigured) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(stringResource(R.string.cloud_sync_revisions_title), style = MaterialTheme.typography.titleLarge)
                    TextButton(
                        onClick = { scope.launch { refreshSnapshots() } },
                        enabled = !refreshing && !operationRunning
                    ) {
                        if (refreshing) CircularProgressIndicator(modifier = Modifier.height(18.dp))
                        else Text(stringResource(R.string.cloud_sync_refresh))
                    }
                }

                if (snapshots.isEmpty() && !refreshing) {
                    Text(stringResource(R.string.cloud_sync_no_revisions), style = MaterialTheme.typography.bodyMedium)
                }
                snapshots.forEach { snapshot ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(formatSnapshotDate(snapshot.createdAt), style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${snapshot.fileCount} files · ${formatFileSize(snapshot.totalBytes)} · ${snapshot.appVersion}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Button(
                                onClick = { restoreConfirmation = snapshot },
                                enabled = !operationRunning && !refreshing && !restartRequired
                            ) {
                                Text(stringResource(R.string.cloud_sync_restore))
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (offlineBackupConfirmation) {
        AlertDialog(
            onDismissRequest = { offlineBackupConfirmation = false },
            title = { Text(stringResource(R.string.cloud_sync_offline_backup_confirm_title)) },
            text = { Text(stringResource(R.string.cloud_sync_offline_backup_confirm_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        offlineBackupConfirmation = false
                        offlineBackupLauncher.launch(newOfflineBackupFilename())
                    },
                    enabled = !operationRunning
                ) {
                    Text(stringResource(R.string.cloud_sync_offline_backup_choose_location))
                }
            },
            dismissButton = {
                TextButton(onClick = { offlineBackupConfirmation = false }) {
                    Text(stringResource(R.string.cloud_sync_not_now))
                }
            }
        )
    }

    if (backupConfirmation && backupPlan != null) {
        val plan = backupPlan!!
        AlertDialog(
            onDismissRequest = {
                backupConfirmation = false
                backupPlan = null
            },
            title = { Text(stringResource(R.string.cloud_sync_backup_confirm_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.cloud_sync_scan_result, formatFileSize(plan.totalBytes), plan.fileCount))
                    Text(stringResource(R.string.cloud_sync_backup_confirm_message, plan.fileCount, formatFileSize(plan.totalBytes)))
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        backupConfirmation = false
                        scope.launch {
                            try {
                                repository.createSnapshot(plan)
                                localMessage = null
                                refreshSnapshots()
                            } catch (cancellation: CancellationException) {
                                throw cancellation
                            } catch (failure: Exception) {
                                localMessage = failure.message ?: "Cloud backup failed."
                            } finally {
                                backupPlan = null
                            }
                        }
                    },
                    enabled = !operationRunning
                ) {
                    Text(stringResource(R.string.cloud_sync_backup_now))
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    backupConfirmation = false
                    backupPlan = null
                }) {
                    Text(stringResource(R.string.cloud_sync_not_now))
                }
            }
        )
    }

    restoreConfirmation?.let { snapshot ->
        AlertDialog(
            onDismissRequest = { restoreConfirmation = null },
            title = { Text(stringResource(R.string.cloud_sync_restore_confirm_title)) },
            text = { Text(stringResource(R.string.cloud_sync_restore_confirm_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        restoreConfirmation = null
                        scope.launch {
                            try {
                                restartRequired = repository.restoreSnapshot(snapshot)
                                if (!restartRequired) VersionsManager.refresh("Cloud backup restore")
                                localMessage = null
                            } catch (cancellation: CancellationException) {
                                throw cancellation
                            } catch (failure: Exception) {
                                localMessage = failure.message ?: "Could not restore this cloud revision."
                            }
                        }
                    },
                    enabled = !operationRunning
                ) {
                    Text(stringResource(R.string.cloud_sync_restore))
                }
            },
            dismissButton = {
                TextButton(onClick = { restoreConfirmation = null }) {
                    Text(stringResource(R.string.cloud_sync_not_now))
                }
            }
        )
    }
}

private fun formatSnapshotDate(value: String): String {
    val instant = runCatching { Instant.parse(value) }.getOrNull()
        ?: value.toLongOrNull()?.let { milliseconds -> runCatching { Instant.ofEpochMilli(milliseconds) }.getOrNull() }
        ?: return value
    return DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM)
        .withZone(ZoneId.systemDefault())
        .format(instant)
}

private fun newOfflineBackupFilename(): String =
    "BLauncher-backup-${SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())}.zip"

private suspend fun deletePartialBackupDocument(context: Context, uri: Uri) {
    withContext(NonCancellable + Dispatchers.IO) {
        runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) }
    }
}
