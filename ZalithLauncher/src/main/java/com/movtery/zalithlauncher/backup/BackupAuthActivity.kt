package com.movtery.zalithlauncher.backup

import android.os.Bundle
import com.movtery.zalithlauncher.R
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
            Toast.makeText(this@BackupAuthActivity, getString(if (ok) R.string.backup_google_success else R.string.backup_google_failed), Toast.LENGTH_LONG).show()
            finish()
        }
    }
}
