package com.movtery.zalithlauncher.backup

import kotlinx.coroutines.flow.MutableStateFlow

/** Safe, predefined diagnostics only; never contains OAuth URLs, tokens, keys or email. */
object BackupAuthFeedback {
    val failure = MutableStateFlow<BackupOAuth.Failure?>(null)
}
