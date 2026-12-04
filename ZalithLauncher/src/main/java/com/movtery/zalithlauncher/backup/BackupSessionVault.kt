package com.movtery.zalithlauncher.backup

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import com.movtery.zalithlauncher.security.CredentialCipher
import java.io.File
import java.security.KeyStore
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/** Existing cloud tokens and legacy sign-in records are device-bound and never exported. */
class BackupSessionVault(private val context: Context) {
    private companion object { val lock = Any() }
    private fun file(name: String): AtomicFile {
        require(name.matches(Regex("[a-z_]+")))
        return AtomicFile(File(context.noBackupFilesDir, "backup-$name.enc"))
    }
    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        return store.getKey("blauncher.backup.session", null) as? SecretKey ?: KeyGenerator.getInstance("AES", "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder("blauncher.backup.session", KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        }.generateKey()
    }
    fun read(name: String): String? = synchronized(lock) { runCatching {
        val f = file(name)
        if (f.baseFile.exists()) CredentialCipher.decrypt(f.readFully(), key(), "BLauncher/Backup/$name") else null
    }.getOrNull() }
    fun write(name: String, text: String) = synchronized(lock) {
        val bytes = CredentialCipher.encrypt(text, key(), "BLauncher/Backup/$name")
        val f = file(name)
        val stream = f.startWrite()
        try { stream.write(bytes); f.finishWrite(stream) } catch (error: Exception) { f.failWrite(stream); throw error }
    }
    fun delete(name: String) = synchronized(lock) { file(name).delete() }
}
