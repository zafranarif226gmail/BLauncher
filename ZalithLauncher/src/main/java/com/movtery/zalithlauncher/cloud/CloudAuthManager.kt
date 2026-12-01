/*
 * Zalith Launcher 2
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.movtery.zalithlauncher.cloud

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.TimeUnit

/** Dropbox identity shown on the cloud-backup settings screen. */
data class CloudUser(
    val id: String,
    val email: String?,
    val displayName: String?
)

data class CloudAuthUiState(
    val user: CloudUser? = null,
    val busy: Boolean = false,
    val message: String? = null
)

private data class CloudSession(
    val accessToken: String,
    val refreshToken: String,
    val expiresAtMillis: Long,
    val user: CloudUser
)

/** Dropbox OAuth 2 authorization-code flow with PKCE; the app secret is never used on-device. */
object CloudAuthManager {
    private val lock = Any()
    private val refreshMutex = Mutex()
    private val random = SecureRandom()
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    @Volatile private var sessionStore: CloudSessionStore? = null
    @Volatile private var session: CloudSession? = null
    private val _state = MutableStateFlow(CloudAuthUiState())
    val state = _state.asStateFlow()

    fun initialize(context: Context) {
        synchronized(lock) {
            if (sessionStore != null) return
            val store = CloudSessionStore(context.applicationContext)
            sessionStore = store
            val restored = runCatching { store.readSession()?.let(::decodeStoredSession) }.getOrNull()
            session = restored
            _state.value = CloudAuthUiState(user = restored?.user)
        }
    }

    /** Starts Dropbox sign-in using the app's least-privilege App Folder scope. */
    fun startDropboxSignIn(context: Context) {
        CloudConfig.requireConfigured()
        val store = requireStore()
        val verifier = newCodeVerifier()
        val challenge = Base64.encodeToString(
            MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII)),
            Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP
        )
        val state = newCodeVerifier()
        store.savePendingAuthRequest(
            JSONObject()
                .put("verifier", verifier)
                .put("state", state)
                .toString()
        )

        val authorizeUri = Uri.parse(CloudConfig.AUTHORIZE_URL)
            .buildUpon()
            .appendQueryParameter("client_id", CloudConfig.appKey)
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("redirect_uri", CloudConfig.redirectUri)
            .appendQueryParameter("token_access_type", "offline")
            .appendQueryParameter("code_challenge", challenge)
            .appendQueryParameter("code_challenge_method", "S256")
            .appendQueryParameter("state", state)
            .appendQueryParameter("scope", CloudConfig.REQUIRED_SCOPES)
            .build()

        try {
            val intent = Intent(Intent.ACTION_VIEW, authorizeUri)
            if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            _state.value = _state.value.copy(message = null)
        } catch (failure: Exception) {
            store.consumePendingAuthRequest()
            _state.value = _state.value.copy(message = "Could not open the Dropbox sign-in page.")
            throw failure
        }
    }

    /** Validates Dropbox's custom-scheme callback, PKCE state, and authorization code. */
    suspend fun handleOAuthRedirect(uri: Uri?) {
        val current = session
        _state.value = _state.value.copy(busy = true, message = null)
        try {
            require(uri != null) { "The Dropbox sign-in callback did not include a URL." }
            require(isExpectedRedirect(uri)) { "The Dropbox sign-in callback URL did not match this app." }

            val pendingSerialized = requireStore().readPendingAuthRequest()
                ?: throw IOException("The Dropbox sign-in request expired. Start sign-in again.")
            val pendingJson = runCatching { JSONObject(pendingSerialized) }.getOrElse {
                throw IOException("The Dropbox sign-in request is invalid. Start sign-in again.")
            }
            val pendingVerifier = pendingJson.optString("verifier").takeIf(String::isNotBlank)
                ?: throw IOException("The Dropbox sign-in request is invalid. Start sign-in again.")
            val pendingState = pendingJson.optString("state").takeIf(String::isNotBlank)
                ?: throw IOException("The Dropbox sign-in request is invalid. Start sign-in again.")
            require(uri.getQueryParameter("state") == pendingState) {
                "Dropbox sign-in state did not match. Start sign-in again."
            }
            requireStore().consumePendingAuthRequest()

            val providerError = uri.getQueryParameter("error_description")
                ?: uri.getQueryParameter("error")
            if (!providerError.isNullOrBlank()) {
                _state.value = CloudAuthUiState(
                    user = current?.user,
                    message = providerError.take(MAX_ERROR_LENGTH)
                )
                return
            }

            val code = uri.getQueryParameter("code")
            require(!code.isNullOrBlank()) { "Dropbox sign-in did not return an authorization code. Try again." }

            val tokenResponse = postTokenForm(
                FormBody.Builder()
                    .add("code", code)
                    .add("grant_type", "authorization_code")
                    .add("client_id", CloudConfig.appKey)
                    .add("code_verifier", pendingVerifier)
                    .add("redirect_uri", CloudConfig.redirectUri)
                    .build()
            )
            val accessToken = tokenResponse.optString("access_token")
                .takeUnless { it.isBlank() || it == "null" }
                ?: throw IOException("Dropbox did not return an access token.")
            val refreshToken = tokenResponse.optString("refresh_token")
                .takeUnless { it.isBlank() || it == "null" }
                ?: throw IOException("Dropbox did not return a refresh token. Restart sign-in and approve offline access.")
            val user = fetchCurrentAccount(accessToken)
            val signedIn = CloudSession(
                accessToken = accessToken,
                refreshToken = refreshToken,
                expiresAtMillis = expiryFrom(tokenResponse),
                user = user
            )
            persist(signedIn)
            _state.value = CloudAuthUiState(user = signedIn.user)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (failure: Exception) {
            _state.value = CloudAuthUiState(
                user = current?.user,
                message = failure.message?.take(MAX_ERROR_LENGTH) ?: "Dropbox sign-in failed. Try again."
            )
        } finally {
            _state.value = _state.value.copy(busy = false)
        }
    }

    suspend fun validAccessToken(): String = refreshMutex.withLock {
        CloudConfig.requireConfigured()
        val current = session ?: throw IOException("Sign in with Dropbox before using cloud backups.")
        if (current.expiresAtMillis > System.currentTimeMillis() + TOKEN_REFRESH_MARGIN_MS) {
            return@withLock current.accessToken
        }

        try {
            val refreshed = postTokenForm(
                FormBody.Builder()
                    .add("grant_type", "refresh_token")
                    .add("refresh_token", current.refreshToken)
                    .add("client_id", CloudConfig.appKey)
                    .build()
            )
            val accessToken = refreshed.optString("access_token")
                .takeUnless { it.isBlank() || it == "null" }
                ?: throw IOException("Dropbox did not return a refreshed access token.")
            val updated = current.copy(
                accessToken = accessToken,
                refreshToken = refreshed.optString("refresh_token")
                    .takeUnless { it.isBlank() || it == "null" }
                    ?: current.refreshToken,
                expiresAtMillis = expiryFrom(refreshed)
            )
            persist(updated)
            updated.accessToken
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (failure: DropboxOAuthException) {
            if (failure.statusCode == 400 && failure.oauthError == "invalid_grant") {
                clearLocalSession()
                throw IOException("Your Dropbox session expired. Sign in again.", failure)
            }
            throw IOException("Could not refresh your Dropbox session. Check your connection and try again.", failure)
        }
    }

    suspend fun signOut() {
        val current = session
        try {
            if (current != null && CloudConfig.isConfigured) {
                withContext(Dispatchers.IO) {
                    val request = Request.Builder()
                        .url(CloudConfig.apiEndpoint("/2/auth/token/revoke"))
                        .header("Authorization", "Bearer ${current.accessToken}")
                        .post(ByteArray(0).toRequestBody(null))
                        .build()
                    httpClient.newCall(request).execute().use { /* best-effort token revocation */ }
                }
            }
        } finally {
            clearLocalSession()
        }
    }

    fun setMessage(message: String?) {
        _state.value = _state.value.copy(message = message)
    }

    private suspend fun postTokenForm(form: FormBody): JSONObject = withContext(Dispatchers.IO) {
        CloudConfig.requireConfigured()
        val request = Request.Builder()
            .url(CloudConfig.TOKEN_URL)
            .header("Accept", "application/json")
            .post(form)
            .build()
        httpClient.newCall(request).execute().use { response ->
            val bodyText = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val error = runCatching { JSONObject(bodyText) }.getOrNull()
                throw DropboxOAuthException(
                    statusCode = response.code,
                    oauthError = error?.optString("error").orEmpty(),
                    message = error?.optString("error_description")?.takeIf(String::isNotBlank)
                        ?: "Dropbox OAuth request failed (HTTP ${response.code})."
                )
            }
            JSONObject(bodyText)
        }
    }

    private suspend fun fetchCurrentAccount(accessToken: String): CloudUser = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(CloudConfig.apiEndpoint("/2/users/get_current_account"))
            .header("Authorization", "Bearer $accessToken")
            .header("Content-Type", "application/json")
            .post("{}".toRequestBody(jsonMediaType))
            .build()
        httpClient.newCall(request).execute().use { response ->
            val bodyText = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException(dropboxErrorMessage(response.code, bodyText, "Could not read the Dropbox account profile."))
            }
            val json = JSONObject(bodyText)
            val name = json.optJSONObject("name")
            val id = json.optString("account_id").takeUnless { it.isBlank() || it == "null" }
                ?: throw IOException("Dropbox did not identify the signed-in account.")
            CloudUser(
                id = id,
                email = json.optString("email").takeUnless { it.isBlank() || it == "null" },
                displayName = name?.optString("display_name")?.takeUnless { it.isBlank() || it == "null" }
            )
        }
    }

    private fun persist(value: CloudSession) {
        requireStore().writeSession(
            JSONObject()
                .put("access_token", value.accessToken)
                .put("refresh_token", value.refreshToken)
                .put("expires_at_millis", value.expiresAtMillis)
                .put("user_id", value.user.id)
                .put("email", value.user.email)
                .put("display_name", value.user.displayName)
                .toString()
        )
        session = value
    }

    private fun decodeStoredSession(serialized: String): CloudSession {
        val stored = JSONObject(serialized)
        return CloudSession(
            accessToken = stored.getString("access_token"),
            refreshToken = stored.getString("refresh_token"),
            expiresAtMillis = stored.getLong("expires_at_millis"),
            user = CloudUser(
                id = stored.getString("user_id"),
                email = stored.optString("email").takeUnless { it.isBlank() || it == "null" },
                displayName = stored.optString("display_name").takeUnless { it.isBlank() || it == "null" }
            )
        )
    }

    private fun clearLocalSession() {
        session = null
        sessionStore?.clear()
        _state.value = CloudAuthUiState()
    }

    private fun requireStore(): CloudSessionStore =
        sessionStore ?: throw IllegalStateException("Cloud authentication has not been initialized.")

    private fun newCodeVerifier(): String {
        val bytes = ByteArray(32).also(random::nextBytes)
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
    }

    private fun expiryFrom(json: JSONObject): Long {
        val expiresIn = json.optLong("expires_in", 0L)
        if (expiresIn <= 0L) throw IOException("Dropbox returned an invalid token lifetime.")
        return System.currentTimeMillis() + expiresIn * 1000L
    }

    private fun isExpectedRedirect(uri: Uri): Boolean {
        val expected = Uri.parse(CloudConfig.redirectUri)
        return uri.scheme == expected.scheme && uri.host == expected.host && uri.path == expected.path
    }

    private fun dropboxErrorMessage(statusCode: Int, body: String, fallback: String): String =
        runCatching {
            val json = JSONObject(body)
            json.optString("error_summary").takeIf(String::isNotBlank)
                ?: json.optJSONObject("error")?.toString()?.takeIf(String::isNotBlank)
                ?: json.optString("error_description").takeIf(String::isNotBlank)
        }.getOrNull()?.take(MAX_ERROR_LENGTH) ?: "$fallback (HTTP $statusCode)."

    private class DropboxOAuthException(
        val statusCode: Int,
        val oauthError: String,
        message: String
    ) : IOException(message.take(MAX_ERROR_LENGTH))

    private const val TOKEN_REFRESH_MARGIN_MS = 60_000L
    private const val MAX_ERROR_LENGTH = 300
}
