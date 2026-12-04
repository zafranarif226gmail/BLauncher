package com.movtery.zalithlauncher.backup

import org.junit.Assert.*
import org.junit.Test

class BackupOAuthTest {
    private fun failure(query: String? = null, fragment: String? = null): BackupOAuth.Failure {
        try { BackupOAuth.callbackCode(query, fragment); fail("Callback should be rejected") }
        catch (e: BackupOAuth.LoginException) { return e.failure }
        error("unreachable")
    }
    @Test fun pkceCodeIsReadFromQuery() {
        assertEquals("test-auth-code", BackupOAuth.callbackCode("code=test-auth-code", null))
    }
    @Test fun queryAndFragmentErrorsAreNotMisreportedAsExpiredLocalRequest() {
        val error = "error=server_error&error_code=unexpected_failure&error_description=Unable+to+exchange+external+code%3A+invalid_client"
        assertEquals(BackupOAuth.Failure.PROVIDER_CONFIGURATION, failure(query = error))
        assertEquals(BackupOAuth.Failure.PROVIDER_CONFIGURATION, failure(fragment = error))
    }
    @Test fun providerDenialIsDistinctFromLocalExpiry() {
        assertEquals(BackupOAuth.Failure.CANCELLED, failure(fragment = "error=access_denied"))
        assertEquals(BackupOAuth.Failure.REQUEST_EXPIRED, BackupOAuth.serverFailure("flow_state_expired"))
        assertEquals(BackupOAuth.Failure.VERIFIER_MISMATCH, BackupOAuth.serverFailure("bad_code_verifier"))
    }
    @Test fun serverErrorTakesPrecedenceOverCodeAndProviderDescriptionsAreNeverDisplayed() {
        val secret = "sensitive-access-token-123"
        val result = failure(query = "code=unused&error=server_error&error_description=$secret")
        assertEquals(BackupOAuth.Failure.SERVER_CALLBACK, result)
        assertFalse(result.explanation.contains(secret))
    }
    @Test fun duplicateCodeAndMalformedCallbacksAreRejected() {
        assertEquals(BackupOAuth.Failure.INVALID_CALLBACK, failure("code=a&code=b"))
        assertEquals(BackupOAuth.Failure.INVALID_CALLBACK, failure("code=a", "code=b"))
        assertEquals(BackupOAuth.Failure.INVALID_CALLBACK, failure("code="))
        assertEquals(BackupOAuth.Failure.INVALID_CALLBACK, failure("code=%0Asecret"))
        assertEquals(BackupOAuth.Failure.INVALID_CALLBACK, failure("code=%not-valid"))
        assertEquals(BackupOAuth.Failure.INVALID_CALLBACK, failure())
        assertEquals(BackupOAuth.Failure.INVALID_CALLBACK, failure("code=" + "a".repeat(17_000)))
    }
    @Test fun unknownServerErrorsAreSafeAndDoNotExposeCallbackTokensOrEmail() {
        val failure = BackupOAuth.serverFailure("some_future_code", "callback=https://example.test/?access_token=private email=user@example.test")
        assertEquals(BackupOAuth.Failure.SERVER_CALLBACK, failure)
        assertFalse(failure.explanation.contains("access_token"))
        assertFalse(failure.explanation.contains("user@example.test"))
    }
    @Test fun failedTokenExchangeGetsSpecificSafeClassification() {
        assertEquals(BackupOAuth.Failure.PROVIDER_CONFIGURATION, BackupOAuth.serverFailure("invalid_client"))
        assertEquals(BackupOAuth.Failure.PROVIDER_CONFIGURATION, BackupOAuth.serverFailure("unexpected_failure", "Unable to exchange external code"))
        assertEquals(BackupOAuth.Failure.REQUEST_EXPIRED, BackupOAuth.serverFailure("invalid_grant"))
        assertEquals(BackupOAuth.Failure.VERIFIER_MISMATCH, BackupOAuth.serverFailure("validation_failed", "code verifier does not match"))
    }
    @Test fun freshnessUsesLocalRequestTimeAndOnlyRealTimeoutsExpire() {
        val now = 1_000_000L
        assertTrue(BackupOAuth.requestIsFresh(now, now))
        assertTrue(BackupOAuth.requestIsFresh(now - 600_000, now))
        assertFalse(BackupOAuth.requestIsFresh(now - 600_001, now))
        assertFalse(BackupOAuth.requestIsFresh(now + 1, now))
    }
    @Test fun supabaseMirroredQueryAndFragmentErrorsAreNotInvalidCallbacks() {
        // This is Supabase Auth redirectErrors' real wire shape. The fragment
        // repeats the query's error fields and adds an empty sb marker.
        val query = "error=server_error&error_code=unexpected_failure&error_description=Unable+to+exchange+external+code%3A+test"
        val fragment = "$query&sb="
        assertEquals(BackupOAuth.Failure.PROVIDER_CONFIGURATION, failure(query, fragment))
    }
    @Test fun mirroredErrorComparisonUsesDecodedValues() {
        val query = "error=server_error&error_description=Unable+to+exchange+external+code"
        val fragment = "sb=&error_description=Unable%20to%20exchange%20external%20code&error=server_error"
        assertEquals(BackupOAuth.Failure.PROVIDER_CONFIGURATION, failure(query, fragment))
    }
    @Test fun mirroredDenialAndExpiredErrorsKeepTheirRealDiagnostic() {
        assertEquals(BackupOAuth.Failure.CANCELLED, failure("error=access_denied", "error=access_denied&sb="))
        assertEquals(BackupOAuth.Failure.REQUEST_EXPIRED, failure("error_code=flow_state_expired", "error_code=flow_state_expired&sb="))
    }
    @Test fun conflictingQueryAndFragmentErrorMetadataIsRejected() {
        assertEquals(BackupOAuth.Failure.INVALID_CALLBACK, failure("error=server_error", "error=access_denied"))
        assertEquals(BackupOAuth.Failure.INVALID_CALLBACK, failure("error=server_error&error_code=a", "error=server_error&error_code=b"))
        assertEquals(BackupOAuth.Failure.INVALID_CALLBACK, failure("error=server_error&error_description=a", "error=server_error&error_description=b"))
    }
    @Test fun identicalDuplicateCodesAreStillRejected() {
        assertEquals(BackupOAuth.Failure.INVALID_CALLBACK, failure("code=same", "code=same"))
        assertEquals(BackupOAuth.Failure.INVALID_CALLBACK, failure("code=same&code=same"))
        assertEquals(BackupOAuth.Failure.INVALID_CALLBACK, failure("error=server_error&error=server_error"))
    }
    @Test fun successCodeWithEmptySupabaseFragmentRemainsValid() {
        assertEquals("test-auth-code", BackupOAuth.callbackCode("code=test-auth-code", "sb="))
        assertEquals("test-auth-code", BackupOAuth.callbackCode("code=test-auth-code", ""))
    }
    @Test fun mirroredErrorCannotBeUsedToAcceptAnAuthorizationCodeOrLeakSecrets() {
        val secret = "do-not-display-token-or-provider-details"
        val fields = "error=server_error&error_description=$secret"
        val result = failure("code=do-not-accept&$fields", "$fields&sb=")
        assertEquals(BackupOAuth.Failure.SERVER_CALLBACK, result)
        assertFalse(result.explanation.contains(secret))
    }
}
