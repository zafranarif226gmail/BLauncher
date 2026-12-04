package com.movtery.zalithlauncher.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.movtery.zalithlauncher.utils.network.ConnectivityStatus
import androidx.lifecycle.compose.LifecycleEventEffect
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.backup.BackupCloud
import com.movtery.zalithlauncher.backup.StartupSignInPolicy
import com.movtery.zalithlauncher.setting.AllSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Startup clip -> optional Google backup login -> launcher. Never launches a browser without a tap. */
@Composable
fun StartupGoogleSignIn() {
    val context = LocalContext.current
    val online by ConnectivityStatus.online.collectAsStateWithLifecycle()
    val authFailure by com.movtery.zalithlauncher.backup.BackupAuthFeedback.failure.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val introEnabled = rememberSaveable { AllSettings.startupIntro.state }
    var introFinished by rememberSaveable { mutableStateOf(false) }
    var dismissed by rememberSaveable { mutableStateOf(false) }
    var sessionChecked by remember { mutableStateOf(false) }
    var signedIn by remember { mutableStateOf(false) }
    var working by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var signInJob by remember { mutableStateOf<Job?>(null) }
    val browserHint = stringResource(R.string.startup_google_browser_hint)
    val failedHint = stringResource(R.string.startup_google_failed)

    // OAuth returns via BackupAuthActivity. It saves the encrypted session before
    // finishing, so the launcher's next resume can advance without replaying the video.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        scope.launch {
            signedIn = withContext(Dispatchers.IO) { BackupCloud.signedInAs(context) != null }
            sessionChecked = true
        }
    }
    fun skip() {
        signInJob?.cancel()
        working = false
        dismissed = true
    }

    // Once startup has continued offline, reconnection must not interrupt the user
    // with an unexpected login screen. Settings → Other → Backup remains available.
    LaunchedEffect(online, introFinished) {
        if (!online && (!introEnabled || introFinished)) skip()
    }

    when (StartupSignInPolicy.stage(introEnabled, introFinished, sessionChecked, signedIn, dismissed, online)) {
        StartupSignInPolicy.Stage.INTRO -> IntroVideo("blauncher.mp4") { introFinished = true }
        StartupSignInPolicy.Stage.FINISHED -> Unit
        else -> Dialog(onDismissRequest = { skip() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Box(Modifier.fillMaxSize().systemBarsPadding(), contentAlignment = Alignment.Center) {
                    Column(
                        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth()
                            .verticalScroll(rememberScrollState()).padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Image(painterResource(R.drawable.img_launcher), contentDescription = null, modifier = Modifier.size(72.dp))
                        Text(stringResource(R.string.startup_google_title), style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                        Text(stringResource(R.string.startup_google_summary), textAlign = TextAlign.Center)
                        if (!sessionChecked || working) LinearProgressIndicator(Modifier.fillMaxWidth())
                        Button(
                            enabled = sessionChecked && !working,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                working = true
                                message = null
                                signInJob = scope.launch {
                                    try {
                                        BackupCloud.signIn(context)
                                        message = browserHint
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (_: Exception) {
                                        message = failedHint
                                    } finally {
                                        working = false
                                    }
                                }
                            }
                        ) { Text(stringResource(R.string.startup_google_continue)) }
                        TextButton(onClick = { skip() }, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.startup_google_not_now))
                        }
                        authFailure?.let { failure ->
                            Text("${failure.explanation}\nDiagnostic: ${failure.name}", textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                        }
                        message?.let { Text(it, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium) }
                        Text(stringResource(R.string.startup_google_privacy), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}
