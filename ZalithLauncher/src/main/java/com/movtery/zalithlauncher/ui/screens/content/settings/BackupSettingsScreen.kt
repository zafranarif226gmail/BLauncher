package com.movtery.zalithlauncher.ui.screens.content.settings

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.movtery.zalithlauncher.backup.*
import com.movtery.zalithlauncher.ui.base.BaseScreen
import com.movtery.zalithlauncher.ui.screens.NestedNavKey
import com.movtery.zalithlauncher.ui.screens.NormalNavKey
import com.movtery.zalithlauncher.ui.screens.TitledNavKey
import com.movtery.zalithlauncher.ui.screens.navigateOnce
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.util.UUID

@Composable
fun BackupSettingsScreen(key: NestedNavKey.Settings, settingsScreenKey: TitledNavKey?, mainScreenKey: TitledNavKey?) {
    val context = LocalContext.current
    val authFailure by BackupAuthFeedback.failure.collectAsStateWithLifecycle()
    val online by com.movtery.zalithlauncher.utils.network.ConnectivityStatus.online.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var working by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var latest by remember { mutableStateOf(BackupManager.latest(context)) }
    var confirmRestore by remember { mutableStateOf(false) }
    var publisherCopy by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf<String?>(null) }
    var remote by remember { mutableStateOf<List<BackupCloud.RemoteBackup>>(emptyList()) }
    var cloudToDelete by remember { mutableStateOf<BackupCloud.RemoteBackup?>(null) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        scope.launch { email = withContext(Dispatchers.IO) { BackupCloud.signedInAs(context) } }
    }
    fun runAction(block: suspend () -> Unit) {
        working = true; message = ""; progress = "Working…"
        scope.launch {
            try { block() }
            catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) {
                message = if (e is javax.crypto.AEADBadTagException) "Wrong backup password or modified backup. Existing data was not changed."
                    else e.message?.take(300) ?: "Backup operation failed. Existing completed backups are preserved."
            } finally { working = false }
        }
    }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        val source = latest
        if (uri != null && source != null) runAction {
            withContext(Dispatchers.IO) {
                context.contentResolver.openOutputStream(uri, "w")?.use { output -> source.inputStream().use { it.copyTo(output, 1024 * 1024) } }
                    ?: error("The chosen provider did not allow writing the ZIP")
            }
            message = "ZIP exported. If you chose a cloud file provider, check its app to confirm synchronization. The local copy is preserved."
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val uri = result.data?.data
        if (result.resultCode == Activity.RESULT_OK && uri != null) {
            val pass = password.toCharArray()
            password = ""; confirmation = ""
            runAction {
                val local = File(context.cacheDir, "backup-import-${UUID.randomUUID()}.zip")
                try {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            local.outputStream().use { output ->
                                val buffer = ByteArray(1024 * 1024); var count = 0L
                                while (true) {
                                    val n = input.read(buffer); if (n < 0) break
                                    count += n
                                    check(count <= BackupArchive.MAX_BYTES + 2L * 1024 * 1024 * 1024 && local.parentFile!!.usableSpace > n + 512L * 1024 * 1024) { "Not enough space or backup exceeds the safety limit" }
                                    output.write(buffer, 0, n)
                                }
                            }
                        } ?: error("Cannot read the selected ZIP")
                    }
                    val info = BackupManager.stageRestore(context, local, pass) { count -> scope.launch { progress = "Verified $count files" } }
                    message = "Verified ${info.files.size} files. Close and reopen BLauncher to apply the restore. Keep the source ZIP until you confirm your data."
                } finally { pass.fill('\u0000'); local.delete() }
            }
        }
    }
    fun openPicker() {
        val standard = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            type = "*/*"; addCategory(Intent.CATEGORY_OPENABLE)
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val preferred = Intent(Intent.ACTION_GET_CONTENT).apply {
            type = "application/zip"; addCategory(Intent.CATEGORY_OPENABLE)
            setPackage("ru.zdevs.zarchiver"); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try { picker.launch(if (preferred.resolveActivity(context.packageManager) != null) preferred else standard) }
        catch (_: Exception) { try { picker.launch(standard) } catch (_: Exception) { message = "No compatible file picker is available on this device." } }
    }
    BackHandler(working) { }
    BaseScreen(Triple(key, mainScreenKey, false), Triple(NormalNavKey.Settings.Backup, settingsScreenKey, false)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TextButton(enabled = !working, onClick = {
                if (key.backStack.size > 1) key.backStack.removeLastOrNull()
                else key.backStack.navigateOnce(NormalNavKey.Settings.Other)
            }) { Text(androidx.compose.ui.res.stringResource(com.movtery.zalithlauncher.R.string.settings_backup_back)) }
            Text("Backup", style = MaterialTheme.typography.headlineSmall)
            Text("Encrypted full ZIP: accessible worlds, players, mods, modpacks, launcher settings and account records. Close the game and finish downloads first. Keep the password: it cannot be recovered. Expired accounts may need sign-in again.")
            OutlinedTextField(password, { password = it }, enabled = !working, label = { Text("Backup password (at least 12 characters)") },
                visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(confirmation, { confirmation = it }, enabled = !working, label = { Text("Confirm password for a new backup") },
                visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), singleLine = true, modifier = Modifier.fillMaxWidth())
            Button(enabled = !working && password.length >= 12 && password == confirmation, onClick = {
                val pass = password.toCharArray(); password = ""; confirmation = ""
                runAction {
                    try {
                        latest = BackupManager.create(context, pass) { count -> scope.launch { progress = "Backing up $count files" } }
                        message = "Encrypted backup completed and preserved locally. Export it or upload it below."
                    } finally { pass.fill('\u0000') }
                }
            }) { Text("Create full encrypted backup") }
            latest?.let { file ->
                Text("Latest completed backup: ${file.name} · ${file.length() / 1024 / 1024} MiB")
                Button(enabled = !working, onClick = { export.launch(file.name) }) { Text("Download backup (.zip)") }
                OutlinedButton(enabled = !working, onClick = {
                    runAction {
                        val share = withContext(Dispatchers.IO) {
                            val folder = File(context.cacheDir, "backup-share").apply { mkdirs() }
                            check(folder.usableSpace > file.length() + 512L * 1024 * 1024) { "Not enough space to prepare sharing" }
                            file.copyTo(File(folder, file.name), overwrite = true)
                        }
                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", share)
                        val intent = Intent(Intent.ACTION_SEND).apply { type = "application/zip"; putExtra(Intent.EXTRA_STREAM, uri); clipData = android.content.ClipData.newRawUri("Encrypted BLauncher backup", uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                        val dropbox = Intent(intent).setPackage("com.dropbox.android")
                        context.startActivity(if (dropbox.resolveActivity(context.packageManager) != null) dropbox else Intent.createChooser(intent, "Save encrypted backup to your Dropbox"))
                        message = "Finish saving in your Dropbox app. BLauncher cannot confirm another app’s upload; the local ZIP is preserved."
                    }
                }) { Text("Save to my Dropbox / share ZIP") }
            }
            HorizontalDivider()
            Text("Restore", style = MaterialTheme.typography.titleLarge)
            Text("Only completed backups can recover data. A crash cannot recreate changes that were never backed up. ZIP files from other tools are not accepted as verified BLauncher backups.")
            Button(enabled = !working && password.isNotEmpty(), onClick = { confirmRestore = true }) { Text("Download from backup (.zip)") }
            if (BackupManager.hasPendingRestore(context)) {
                Text("A verified restore is pending. Close BLauncher completely, then reopen it to apply.")
            }
            HorizontalDivider()
            if (!online) Text("Offline mode: local ZIP backup and restore work without internet. Google sign-in and cloud transfers become available when internet returns.")
            Text("Google account and private cloud backup", style = MaterialTheme.typography.titleLarge)
            Text("Hosted storage is limited to 256 MiB per user per provider. Larger backups can be exported locally or saved to your own Dropbox app.", style = MaterialTheme.typography.bodySmall)
            authFailure?.let { Text("${it.explanation}\nDiagnostic: ${it.name}", color = MaterialTheme.colorScheme.error) }
            Text(email?.let { "Signed in as $it" } ?: "Not signed in. Google sign-in is for backups, not Minecraft entitlement.")
            Text("Cloud sign-in requires the publisher to enable Google in Supabase with a rotated client secret. Local ZIP backup does not need Google.", style = MaterialTheme.typography.bodySmall)
            Button(enabled = !working && online, onClick = { runAction { BackupCloud.signIn(context) } }) { Text("Sign in with Google") }
            if (email != null) {
                TextButton(enabled = !working, onClick = { runAction { BackupCloud.signOut(context); email = null; remote = emptyList(); message = "Signed out of cloud backups" } }) { Text("Sign out") }
                Row {
                    Checkbox(checked = publisherCopy, onCheckedChange = { publisherCopy = it }, enabled = !working)
                    Text("Also save an encrypted copy to the publisher’s Dropbox, or use it if Supabase is full. The publisher receives only the encrypted ZIP.", Modifier.weight(1f))
                }
                Button(enabled = !working && online && latest != null, onClick = {
                    val source = latest!!
                    runAction {
                        var primarySaved = false
                        try {
                            BackupCloud.upload(context, source, false) { a,b -> scope.launch { progress = "Supabase: $a / $b parts" } }
                            primarySaved = true
                        } catch (e: BackupCloud.CloudFailure) { if (!e.capacity || !publisherCopy) throw e }
                        if (publisherCopy) {
                            try {
                                BackupCloud.upload(context, source, true) { a,b -> scope.launch { progress = "Publisher Dropbox: $a / $b parts" } }
                                message = if (primarySaved) "Saved to Supabase and publisher Dropbox. Local ZIP preserved." else "Supabase full; saved to publisher Dropbox. Local ZIP preserved."
                            } catch (e: Exception) {
                                message = if (primarySaved) "Saved to Supabase. Publisher Dropbox copy failed or is not configured; local ZIP preserved."
                                    else "Cloud storage unavailable. Use Download backup (.zip) or your own Dropbox; the local ZIP is preserved."
                            }
                        } else message = "Saved privately to Supabase. Local ZIP preserved."
                        remote = BackupCloud.list(context)
                    }
                }) { Text("Upload completed backup") }
                OutlinedButton(enabled = !working && online, onClick = { runAction { remote = BackupCloud.list(context); message = "Loaded ${remote.size} cloud backups" } }) { Text("Refresh my cloud backups") }
                remote.forEach { backup ->
                    Text("${backup.createdAt} · ${backup.provider} · ${backup.size / 1024 / 1024} MiB · ${backup.status}")
                    OutlinedButton(enabled = !working && online && backup.status == "ready", onClick = { runAction {
                        latest = BackupCloud.download(context, backup) { a,b -> scope.launch { progress = "Downloading $a / $b parts" } }
                        message = "Cloud ZIP downloaded and SHA-256 checked. Enter its password and use Download from backup (.zip) to restore."
                    } }) { Text("Download this cloud ZIP") }
                    if (backup.provider == "supabase") TextButton(enabled = !working && online, onClick = {
                        cloudToDelete = backup
                    }) { Text("Delete cloud copy / release space") }
                }
            }
            if (message.isNotEmpty()) Text(message)
        }
    }
    cloudToDelete?.let { backup ->
        AlertDialog(onDismissRequest = { cloudToDelete = null }, title = { Text("Delete this cloud backup?") },
            text = { Text("Only this Supabase cloud copy will be deleted. Export and check your local ZIP first. This cannot be undone.") },
            confirmButton = { TextButton(onClick = {
                cloudToDelete = null
                runAction { BackupCloud.delete(context, backup); remote = BackupCloud.list(context); message = "Cloud copy removed; local ZIPs were not changed." }
            }) { Text("Delete cloud copy") } },
            dismissButton = { TextButton(onClick = { cloudToDelete = null }) { Text("Cancel") } })
    }
    if (confirmRestore) AlertDialog(onDismissRequest = { confirmRestore = false }, title = { Text("Restore all launcher data?") },
        text = { Text("After verification and a fresh launcher start, this replaces the launcher data with the selected backup. Keep a current ZIP before continuing. The password must match the selected backup. ZArchiver will be preferred if it supports ZIP selection; otherwise Android’s file picker opens.") },
        confirmButton = { TextButton(onClick = { confirmRestore = false; openPicker() }) { Text("Choose backup ZIP") } },
        dismissButton = { TextButton(onClick = { confirmRestore = false }) { Text("Cancel") } })
    if (working) AlertDialog(onDismissRequest = {}, title = { Text("Backup operation") }, text = { Column { LinearProgressIndicator(Modifier.fillMaxWidth()); Text(progress) } }, confirmButton = {})
}
