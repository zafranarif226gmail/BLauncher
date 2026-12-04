package com.movtery.zalithlauncher.backup

import android.os.Bundle
import android.os.Process
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.tencent.mmkv.MMKV
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Separate, responsive recovery UI before the normal splash starts consumers of restored files. */
class BackupRestoreActivity : ComponentActivity() {
    private var status by mutableStateOf("Applying verified backup. Do not close BLauncher until this finishes.")
    private var done by mutableStateOf(false)
    private var failed by mutableStateOf(false)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                BackHandler { }
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text("BLauncher backup recovery", style = MaterialTheme.typography.headlineSmall)
                        Text(status)
                        if (!done) LinearProgressIndicator(Modifier.fillMaxWidth())
                        if (done && failed && BackupManager.canCancelRestore(this@BackupRestoreActivity)) {
                            TextButton(onClick = {
                                done = false
                                lifecycleScope.launch {
                                    val cancelled = withContext(Dispatchers.IO) { runCatching { BackupManager.cancelPendingRestore(this@BackupRestoreActivity) }.isSuccess }
                                    if (cancelled) { finishAffinity(); Process.killProcess(Process.myPid()) }
                                    else { status = "Could not cancel safely. Keep the source ZIP and retry recovery."; done = true }
                                }
                            }) { Text("Cancel pending restore and close") }
                        }
                        if (done) Button(onClick = { finishAffinity(); Process.killProcess(Process.myPid()) }) { Text("Close launcher — reopen to continue") }
                    }
                }
            }
        }
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching {
                MMKV.onExit()
                BackupManager.finishPendingRestore(this@BackupRestoreActivity)
            } }
            failed = result.isFailure
            status = if (result.isSuccess) "Recovery finished. Close BLauncher now, then reopen it. Check your worlds and accounts before deleting your ZIP."
                else "Recovery could not finish. Original files or rollback copies are preserved. Keep your ZIP. Close and reopen to retry recovery."
            done = true
        }
    }
}
