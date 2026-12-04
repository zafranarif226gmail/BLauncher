package com.movtery.zalithlauncher.backup

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class BackupAuthActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val uri = intent?.data
        if (uri == null) { finish(); return }
        lifecycleScope.launch {
            val ok = runCatching { BackupCloud.completeSignIn(this@BackupAuthActivity, uri) }.isSuccess
            Toast.makeText(this@BackupAuthActivity, if (ok) "Google backup sign-in completed. Return to Backup settings." else "Sign-in failed or expired. Return to Backup settings and try again.", Toast.LENGTH_LONG).show()
            finish()
        }
    }
}
