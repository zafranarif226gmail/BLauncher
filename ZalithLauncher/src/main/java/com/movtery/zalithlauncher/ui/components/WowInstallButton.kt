package com.movtery.zalithlauncher.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.download.wow.WowInstaller
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Below the home creator credit; creates its own isolated game, no selection required. */
@Composable
fun WowInstallButton(enabled: Boolean = true) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val busy by WowInstaller.busy.collectAsState()
    var show by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var job by remember { mutableStateOf<Job?>(null) }
    var starting by remember { mutableStateOf(false) }
    val active = busy || starting
    var completed by remember { mutableStateOf(false) }
    Button(onClick = { message = ""; completed = false; show = true }, enabled = enabled && !active) {
        Text("wow!")
    }
    if (show) {
        AlertDialog(
            onDismissRequest = { if (!active) show = false },
            title = { Text(stringResource(R.string.wow_title)) },
            text = {
                Column(Modifier.heightIn(max = 340.dp).verticalScroll(rememberScrollState())) {
                    Text(stringResource(R.string.wow_description))
                    Text(stringResource(R.string.wow_warning), color = MaterialTheme.colorScheme.error)
                    if (active) LinearProgressIndicator(Modifier.fillMaxWidth())
                    if (message.isNotBlank()) Text("\n$message")
                }
            },
            confirmButton = {
                if (!completed) TextButton(enabled = !active, onClick = {
                    if (starting || busy) return@TextButton
                    starting = true
                    job = scope.launch {
                        try {
                            message = "Checking this Android device, then installing Minecraft and Forge…"
                            message = WowInstaller.install(context) { update -> withContext(Dispatchers.Main) { message = update } }
                            completed = true
                        } catch (cancelled: CancellationException) {
                            message = "Cancelled. Reopen wow! to check the installation. Existing mods were not overwritten."
                            throw cancelled
                        } catch (failure: Exception) {
                            message = failure.message ?: "Installation failed. Existing mods were not overwritten."
                        } finally { starting = false }
                    }
                }) { Text(stringResource(R.string.wow_install)) }
            },
            dismissButton = {
                TextButton(onClick = { if (active) job?.cancel() else show = false }) {
                    Text(if (active) stringResource(R.string.generic_cancel) else stringResource(R.string.wow_close))
                }
            }
        )
    }
}
