package com.movtery.zalithlauncher.utils.network

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import com.movtery.zalithlauncher.BuildKeys
import com.movtery.zalithlauncher.security.CredentialCipher
import java.io.File
import java.security.KeyStore
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonObject
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/** Local authorized key is encrypted using Android Keystore and excluded from backup. */
object CurseForgeCredentials {
    private const val ALIAS = "blauncher.curseforge.v1"
    @Volatile private var context: Context? = null
    @Volatile private var localKey: String? = null
    fun initialize(context: Context) { this.context = context.applicationContext }

    @Synchronized fun currentKey(): String {
        if (localKey == null) {
            val ctx = context
            if (ctx != null) localKey = runCatching {
                val file = AtomicFile(File(ctx.noBackupFilesDir, "curseforge-key.enc"))
                if (file.baseFile.exists()) CredentialCipher.decrypt(file.readFully(), encryptionKey()) else ""
            }.getOrDefault("")
        }
        return localKey?.takeIf { it.isNotBlank() } ?: BuildKeys.CURSEFORGE_API.trim()
    }

    @Synchronized fun save(key: String) {
        val value = key.trim()
        require(value.isNotEmpty() && value.length <= 4096 && value.all { it.code in 33..126 }) { "Invalid API key" }
        val ctx = checkNotNull(context) { "Credential storage unavailable" }
        val encrypted = CredentialCipher.encrypt(value, encryptionKey())
        val file = AtomicFile(File(ctx.noBackupFilesDir, "curseforge-key.enc"))
        val stream = file.startWrite()
        try {
            stream.write(encrypted)
            file.finishWrite(stream)
        } catch (error: Exception) {
            file.failWrite(stream)
            throw error
        }
        localKey = value
    }

    @Synchronized fun remove() {
        val ctx = checkNotNull(context) { "Credential storage unavailable" }
        AtomicFile(File(ctx.noBackupFilesDir, "curseforge-key.enc")).delete()
        localKey = ""
    }

    private fun encryptionKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        }.generateKey()
    }

    enum class CheckResult { AUTHORIZED, REJECTED, RATE_LIMITED, UNAVAILABLE }

    /** Dedicated client: candidate keys only go to the official API, never a redirect. */
    suspend fun check(key: String): CheckResult = withContext(Dispatchers.IO) {
        val value = key.trim()
        if (value.isEmpty() || value.length > 4096 || value.any { it.code !in 33..126 }) return@withContext CheckResult.REJECTED
        runCatching {
            val client = OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
                .callTimeout(20, TimeUnit.SECONDS).build()
            val request = Request.Builder()
                .url("https://api.curseforge.com/v1/mods/search?gameId=432&pageSize=1")
                .header("x-api-key", value).header("Accept", "application/json")
                .header("User-Agent", "BLauncher/Android").build()
            client.newCall(request).execute().use { response ->
                when (response.code) {
                    200 -> if (Json.parseToJsonElement(response.body.string()).jsonObject["data"] is JsonArray)
                        CheckResult.AUTHORIZED else CheckResult.UNAVAILABLE
                    401, 403 -> CheckResult.REJECTED
                    429 -> CheckResult.RATE_LIMITED
                    else -> CheckResult.UNAVAILABLE
                }
            }
        }.getOrDefault(CheckResult.UNAVAILABLE)
    }
}
