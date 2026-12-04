package com.movtery.zalithlauncher.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.ui.activities.SplashActivity
import com.movtery.zalithlauncher.utils.network.OfflineModeException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** The exchange survives activity recreation; an already-used code is not sent twice on rotation. */
class BackupAuthViewModel : ViewModel() {
    sealed interface Status {
        data object Working : Status
        data object Success : Status
        data class Failed(val failure: BackupOAuth.Failure) : Status
    }
    private val _status = MutableStateFlow<Status>(Status.Working)
    val status = _status.asStateFlow()
    private var started = false
    fun start(context: Context, uri: Uri?) {
        if (started) return
        started = true
        val application = context.applicationContext
        viewModelScope.launch {
            try {
                if (uri == null) throw BackupOAuth.LoginException(BackupOAuth.Failure.INVALID_CALLBACK)
                BackupCloud.completeSignIn(application, uri)
                BackupAuthFeedback.failure.value = null
                _status.value = Status.Success
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                val failure = when (e) {
                    is BackupOAuth.LoginException -> e.failure
                    is OfflineModeException -> BackupOAuth.Failure.OFFLINE
                    is java.io.IOException -> BackupOAuth.Failure.NETWORK
                    else -> BackupOAuth.Failure.UNEXPECTED
                }
                BackupAuthFeedback.failure.value = failure
                _status.value = Status.Failed(failure)
            }
        }
    }
}

class BackupAuthActivity : ComponentActivity() {
    private val model: BackupAuthViewModel by viewModels()
    private fun returnToLauncher() {
        if (isTaskRoot) startActivity(Intent(this, SplashActivity::class.java))
        finish()
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        model.start(this, intent?.data)
        setContent {
            val status by model.status.collectAsStateWithLifecycle()
            LaunchedEffect(status) {
                if (status == BackupAuthViewModel.Status.Success) {
                    Toast.makeText(this@BackupAuthActivity, getString(R.string.backup_google_success), Toast.LENGTH_SHORT).show()
                    returnToLauncher()
                }
            }
            MaterialTheme {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        when (val state = status) {
                            is BackupAuthViewModel.Status.Failed -> {
                                Text("Google sign-in could not finish", style = MaterialTheme.typography.headlineSmall)
                                Text(state.failure.explanation)
                                Text("Diagnostic: ${state.failure.name}", style = MaterialTheme.typography.labelLarge)
                                Text("You can share this diagnostic name. Do not share your keys or browser callback URL.")
                                Button(onClick = { returnToLauncher() }) { Text("Return to BLauncher") }
                            }
                            else -> {
                                Text("Finishing Google sign-in…", style = MaterialTheme.typography.headlineSmall)
                                LinearProgressIndicator(Modifier.fillMaxWidth())
                            }
                        }
                    }
                }
            }
        }
    }
}
