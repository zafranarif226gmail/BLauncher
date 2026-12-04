package com.movtery.zalithlauncher.backup

import java.net.URLDecoder

/** Only predefined diagnostics reach the UI. Callback URLs, codes and server text are never displayed. */
object BackupOAuth {
    enum class Failure(val explanation: String) {
        CANCELLED("Google sign-in was cancelled or access was denied. You can try again or continue offline."),
        PROVIDER_CONFIGURATION("Google could not complete sign-in with the backup server. The publisher must check that the Google client ID and matching secret are from the same Web application client, and that its callback is registered."),
        SERVER_CALLBACK("The backup server could not finish the Google callback. This is not proof that your password was wrong. The publisher needs to check the server Auth logs."),
        REQUEST_EXPIRED("This sign-in request has expired or was already used. Close the old browser login tab and start a fresh sign-in in BLauncher."),
        VERIFIER_MISMATCH("The browser returned to a different sign-in attempt. Start a fresh sign-in and complete only that browser tab."),
        NO_PENDING_REQUEST("This app has no saved sign-in request for that callback. Open BLauncher and start sign-in again on this device."),
        INVALID_CALLBACK("The browser did not return a valid BLauncher sign-in code. Start a fresh sign-in from BLauncher."),
        OFFLINE("Internet was lost while finishing sign-in. Reconnect and start a fresh sign-in, or continue offline."),
        NETWORK("The app could not reach the backup server to finish sign-in. Check your connection and try again."),
        SESSION_STORAGE("BLauncher could not securely save the backup session on this device. No unencrypted session was saved."),
        UNEXPECTED("BLauncher could not finish signing in. Retry once; if it repeats, report this diagnostic code without sharing keys.")
    }
    class LoginException(val failure: Failure) : java.io.IOException(failure.explanation)

    fun callbackCode(query: String?, fragment: String?): String {
        try {
            val fields = listOfNotNull(query, fragment).flatMap { section ->
                require(section.length <= 16_384)
                section.split('&').map { part ->
                    val split = part.split('=', limit = 2)
                    URLDecoder.decode(split[0], "UTF-8") to URLDecoder.decode(split.getOrElse(1) { "" }, "UTF-8")
                }
            }
            require(fields.size <= 64)
            fun value(name: String) = fields.filter { it.first == name }.let { matches ->
                require(matches.size <= 1)
                matches.singleOrNull()?.second
            }
            val error = value("error")
            val errorCode = value("error_code")
            if (error != null || errorCode != null) throw LoginException(serverFailure(errorCode ?: error.orEmpty(), value("error_description").orEmpty()))
            val code = value("code") ?: throw LoginException(Failure.INVALID_CALLBACK)
            require(code.isNotBlank() && code.length <= 4096 && code.none { it.isISOControl() })
            return code
        } catch (e: LoginException) { throw e }
        catch (_: Exception) { throw LoginException(Failure.INVALID_CALLBACK) }
    }

    fun serverFailure(code: String, description: String = ""): Failure {
        val detail = description.take(4096).lowercase()
        return when {
            code in setOf("bad_code_verifier") || detail.contains("code verifier") || detail.contains("code_verifier") -> Failure.VERIFIER_MISMATCH
            code in setOf("flow_state_expired", "flow_state_not_found", "flow_state_already_used", "bad_oauth_state", "invalid_grant") -> Failure.REQUEST_EXPIRED
            code in setOf("bad_oauth_callback", "provider_disabled", "invalid_client", "unauthorized_client") ||
                detail.contains("exchange external code") || detail.contains("invalid_client") || detail.contains("client secret") || detail.contains("redirect_uri_mismatch") -> Failure.PROVIDER_CONFIGURATION
            code == "access_denied" -> Failure.CANCELLED
            else -> Failure.SERVER_CALLBACK
        }
    }

    fun requestIsFresh(created: Long, now: Long) = created <= now && created >= now - 600_000L
}
