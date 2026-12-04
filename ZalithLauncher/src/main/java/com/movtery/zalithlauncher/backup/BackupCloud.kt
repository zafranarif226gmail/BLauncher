package com.movtery.zalithlauncher.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.UUID
import java.util.concurrent.TimeUnit

/** Only a publishable key belongs in a native client. No Google or Dropbox client secret is shipped. */
object BackupCloud {
    const val URL = "https://sxutcchwypczpznjlxzd.supabase.co"
    private const val PUBLIC_KEY = "sb_publishable_w9AMvqsNjZIK2a2KnxfiIQ_C60U0-qg"
    const val REDIRECT = "blauncher-backup://oauth/callback"
    private const val PART = 8 * 1024 * 1024
    private val client = OkHttpClient.Builder().addInterceptor(com.movtery.zalithlauncher.utils.network.OfflineModeInterceptor()).callTimeout(120, TimeUnit.SECONDS).followRedirects(false).build()
    private val mutex = Mutex()
    private val authMutex = Mutex()
    data class Session(val userId: String, val email: String, val accessToken: String, val refreshToken: String, val expiresAt: Long)
    data class RemoteBackup(val id: String, val createdAt: String, val size: Long, val sha256: String, val parts: Int, val provider: String, val status: String = "ready")
    private val gson = com.google.gson.Gson()

    fun signedInAs(context: Context): String? = BackupSessionVault(context).read("session")?.let {
        runCatching { gson.fromJson(it, Session::class.java).email }.getOrNull()
    }

    suspend fun signIn(context: Context) = withContext(Dispatchers.IO) {
        BackupAuthFeedback.failure.value = null
        val settings = request("/auth/v1/settings")
        val enabled = JsonParser.parseString(settings).asJsonObject.getAsJsonObject("external")?.get("google")?.asBoolean == true
        check(enabled) { "Google sign-in is not enabled by the publisher yet. Local encrypted ZIP backup works without signing in." }
        val verifier = Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(32).also(SecureRandom()::nextBytes))
        val pending = JsonObject().apply { addProperty("verifier", verifier); addProperty("created", System.currentTimeMillis()) }
        BackupSessionVault(context).write("pending_oauth", pending.toString())
        val challenge = Base64.getUrlEncoder().withoutPadding().encodeToString(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII)))
        val uri = Uri.parse("$URL/auth/v1/authorize").buildUpon().appendQueryParameter("provider", "google")
            .appendQueryParameter("redirect_to", REDIRECT).appendQueryParameter("code_challenge", challenge)
            .appendQueryParameter("code_challenge_method", "s256").build()
        withContext(Dispatchers.Main) { context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    suspend fun completeSignIn(context: Context, uri: Uri) = withContext(Dispatchers.IO) {
        authMutex.withLock {
            if (uri.scheme != "blauncher-backup" || uri.host != "oauth" || uri.path != "/callback")
                throw BackupOAuth.LoginException(BackupOAuth.Failure.INVALID_CALLBACK)
            // Supabase provider failures can arrive in the fragment, not just the query.
            // Inspect those before blaming the local request age or asking for credentials.
            val code = BackupOAuth.callbackCode(uri.encodedQuery, uri.encodedFragment)
            val vault = BackupSessionVault(context)
            val pending = vault.read("pending_oauth")
                ?: throw BackupOAuth.LoginException(BackupOAuth.Failure.NO_PENDING_REQUEST)
            val p = runCatching { JsonParser.parseString(pending).asJsonObject }.getOrNull()
                ?: throw BackupOAuth.LoginException(BackupOAuth.Failure.NO_PENDING_REQUEST)
            val created = runCatching { p.get("created").asLong }.getOrDefault(0)
            if (!BackupOAuth.requestIsFresh(created, System.currentTimeMillis()))
                throw BackupOAuth.LoginException(BackupOAuth.Failure.REQUEST_EXPIRED)
            val verifier = runCatching { p.get("verifier").asString }.getOrNull()
                ?: throw BackupOAuth.LoginException(BackupOAuth.Failure.NO_PENDING_REQUEST)
            val body = JsonObject().apply { addProperty("auth_code", code); addProperty("code_verifier", verifier) }
            val response = request("/auth/v1/token?grant_type=pkce", "POST", body.toString())
            saveSession(vault, response)
            vault.delete("pending_oauth")
        }
    }

    private fun saveSession(vault: BackupSessionVault, response: String): Session {
        val obj = JsonParser.parseString(response).asJsonObject
        val user = obj.getAsJsonObject("user")
        val session = Session(user.get("id").asString, user.get("email")?.takeUnless { it.isJsonNull }?.asString ?: "Google account", obj.get("access_token").asString,
            obj.get("refresh_token").asString, System.currentTimeMillis() + obj.get("expires_in").asLong * 1000)
        require(session.userId.matches(Regex("[0-9a-fA-F-]{36}")))
        try { vault.write("session", gson.toJson(session)) }
        catch (_: Exception) { throw BackupOAuth.LoginException(BackupOAuth.Failure.SESSION_STORAGE) }
        return session
    }

    private suspend fun session(context: Context): Session = mutex.withLock {
        val vault = BackupSessionVault(context)
        val value = vault.read("session") ?: error("Sign in with Google first")
        val stored = gson.fromJson(value, Session::class.java)
        if (stored.expiresAt > System.currentTimeMillis() + 60_000) stored else {
            val body = JsonObject().apply { addProperty("refresh_token", stored.refreshToken) }
            saveSession(vault, request("/auth/v1/token?grant_type=refresh_token", "POST", body.toString()))
        }
    }

    suspend fun signOut(context: Context) = withContext(Dispatchers.IO) {
        val vault = BackupSessionVault(context)
        val old = vault.read("session")
        vault.delete("session"); vault.delete("pending_oauth")
        if (old != null) runCatching { request("/auth/v1/logout", "POST", "{}", gson.fromJson(old, Session::class.java).accessToken) }
    }

    suspend fun upload(context: Context, archive: File, publisherDropbox: Boolean, progress: (Int, Int) -> Unit): String = withContext(Dispatchers.IO) {
        val session = session(context)
        val id = UUID.randomUUID().toString()
        val parts = ((archive.length() + PART - 1) / PART).toInt()
        val provider = if (publisherDropbox) "publisher_dropbox" else "supabase"
        if (publisherDropbox) {
            val status = JsonParser.parseString(request("/functions/v1/backup-dropbox?action=status", token = session.accessToken)).asJsonObject
            check(status.get("configured")?.asBoolean == true) { "Publisher Dropbox is not configured on the server. Your completed ZIP is still saved locally." }
        }
        val row = JsonObject().apply {
            addProperty("id", id); addProperty("user_id", session.userId); addProperty("size_bytes", archive.length())
            addProperty("sha256", BackupArchive.sha256(archive)); addProperty("parts", parts); addProperty("provider", provider)
        }
        request("/rest/v1/launcher_backups", "POST", row.toString(), session.accessToken)
        try {
            archive.inputStream().use { input ->
                val buffer = ByteArray(PART)
                for (index in 0 until parts) {
                    var read = 0
                    while (read < buffer.size) { val n = input.read(buffer, read, buffer.size - read); if (n < 0) break; read += n }
                    val bytes = buffer.copyOf(read)
                    val path = if (publisherDropbox) "/functions/v1/backup-dropbox?action=upload&id=$id&part=$index" else
                        "/storage/v1/object/launcher-backups/${session.userId}/$id/$index.part"
                    requestBytes(path, "POST", bytes, session.accessToken)
                    progress(index + 1, parts)
                }
                check(input.read() == -1) { "Backup changed during cloud upload" }
            }
            request("/rest/v1/launcher_backups?id=eq.$id", "PATCH", "{\"status\":\"ready\"}", session.accessToken)
            id
        } catch (error: Throwable) {
            // Keep the uploading row as a reservation until cleanup succeeds; never claim a partial upload is ready.
            runCatching { delete(context, RemoteBackup(id, "", archive.length(), "", parts, provider)) }
            throw error
        }
    }

    suspend fun list(context: Context): List<RemoteBackup> = withContext(Dispatchers.IO) {
        val s = session(context)
        JsonParser.parseString(request("/rest/v1/launcher_backups?order=created_at.desc&limit=100", token = s.accessToken)).asJsonArray.map {
            val o = it.asJsonObject
            RemoteBackup(o["id"].asString, o["created_at"].asString, o["size_bytes"].asLong, o["sha256"].asString, o["parts"].asInt, o["provider"].asString, o["status"].asString)
        }
    }

    suspend fun download(context: Context, backup: RemoteBackup, progress: (Int, Int) -> Unit): File = withContext(Dispatchers.IO) {
        val s = session(context)
        require(backup.id.matches(Regex("[0-9a-fA-F-]{36}")) && backup.parts in 1..12800 && backup.size in 1..BackupArchive.MAX_BYTES)
        val result = File(BackupManager.backupFolder(context), "BLauncher-cloud-${backup.id}.zip")
        val temp = File(result.path + ".incomplete")
        try {
            check(temp.parentFile!!.usableSpace > backup.size + 512L * 1024 * 1024) { "Not enough local space to download backup" }
            temp.outputStream().use { output ->
                var total = 0L
                repeat(backup.parts) { index ->
                    val path = if (backup.provider == "publisher_dropbox") "/functions/v1/backup-dropbox?action=download&id=${backup.id}&part=$index" else
                        "/storage/v1/object/authenticated/launcher-backups/${s.userId}/${backup.id}/$index.part"
                    val bytes = requestBytes(path, "GET", null, s.accessToken)
                    require(bytes.size <= PART && bytes.size.toLong() <= backup.size - total)
                    output.write(bytes); total += bytes.size; progress(index + 1, backup.parts)
                }
                check(total == backup.size) { "Cloud backup is incomplete" }
            }
            check(BackupArchive.sha256(temp) == backup.sha256) { "Cloud backup checksum mismatch" }
            java.nio.file.Files.move(temp.toPath(), result.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING)
            result
        } finally { temp.delete() }
    }

    suspend fun delete(context: Context, backup: RemoteBackup) = withContext(Dispatchers.IO) {
        val s = session(context)
        require(backup.id.matches(Regex("[0-9a-fA-F-]{36}")) && backup.parts in 1..12800)
        if (backup.provider == "publisher_dropbox") request("/functions/v1/backup-dropbox?action=delete&id=${backup.id}", "POST", "{}", s.accessToken)
        else {
            val prefixes = (0 until backup.parts).map { "${s.userId}/${backup.id}/$it.part" }
            prefixes.chunked(100).forEach { paths ->
                request("/storage/v1/object/launcher-backups", "DELETE", gson.toJson(mapOf("prefixes" to paths)), s.accessToken)
            }
        }
        if (backup.provider == "supabase") request("/rest/v1/rpc/release_launcher_backup", "POST",
            gson.toJson(mapOf("backup_id" to backup.id)), s.accessToken)
    }

    class CloudFailure(val capacity: Boolean, message: String): java.io.IOException(message)
    private fun request(path: String, method: String = "GET", body: String? = null, token: String? = null): String =
        requestBytes(path, method, body?.toByteArray(), token, json = true).toString(Charsets.UTF_8)

    private fun requestBytes(path: String, method: String, body: ByteArray?, token: String?, json: Boolean = false): ByteArray {
        com.movtery.zalithlauncher.utils.network.ConnectivityStatus.requireInternet()
        require(path.startsWith('/') && !path.startsWith("//"))
        val builder = Request.Builder().url(URL + path).header("apikey", PUBLIC_KEY)
        if (token != null) builder.header("Authorization", "Bearer $token")
        val contentType = (if (json) "application/json" else "application/octet-stream").toMediaType()
        builder.method(method, if (method in listOf("GET", "HEAD")) null else (body ?: ByteArray(0)).toRequestBody(contentType))
        return client.newCall(builder.build()).execute().use { response ->
            if (!response.isSuccessful) {
                val buffer = ByteArray(4096)
                val n = response.body.byteStream().read(buffer)
                val detail = if (n > 0) String(buffer, 0, n, Charsets.UTF_8) else ""
                if (path.startsWith("/auth/v1/token?grant_type=pkce")) {
                    val error = runCatching { JsonParser.parseString(detail).asJsonObject }.getOrNull()
                    fun field(name: String) = runCatching { error?.get(name)?.asString.orEmpty() }.getOrDefault("")
                    throw BackupOAuth.LoginException(BackupOAuth.serverFailure(field("error_code").ifEmpty { field("error") }, field("msg").ifEmpty { field("error_description") }))
                }
                val quota = response.code in listOf(402, 413, 507) || detail.contains("quota", true) || detail.contains("insufficient_space", true)
                throw CloudFailure(quota, if (quota) "Cloud storage quota reached. Export the completed local ZIP or choose another destination."
                    else if (response.code in listOf(401,403)) "Cloud authorization failed. Sign in again."
                    else "Cloud request failed (HTTP ${response.code}). Your completed local ZIP is preserved.")
            }
            val out = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(64 * 1024)
            response.body.byteStream().use { input ->
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    require(out.size() + n <= PART) { "Cloud response exceeds the safe chunk size" }
                    out.write(buffer, 0, n)
                }
            }
            out.toByteArray()
        }
    }
}
