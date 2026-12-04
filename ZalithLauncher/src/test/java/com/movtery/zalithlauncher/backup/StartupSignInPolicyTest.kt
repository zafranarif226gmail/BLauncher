package com.movtery.zalithlauncher.backup

import com.movtery.zalithlauncher.backup.StartupSignInPolicy.Stage.*
import org.junit.Assert.assertEquals
import org.junit.Test

class StartupSignInPolicyTest {
    @Test fun videoAlwaysPrecedesGooglePrompt() {
        assertEquals(INTRO, StartupSignInPolicy.stage(true, false, true, false, false))
        assertEquals(GOOGLE_SIGN_IN, StartupSignInPolicy.stage(true, true, true, false, false))
    }
    @Test fun signedInUsersStillSeeEnabledVideoButDoNotNeedToSignInAgain() {
        assertEquals(INTRO, StartupSignInPolicy.stage(true, false, true, true, false))
        assertEquals(FINISHED, StartupSignInPolicy.stage(true, true, true, true, false))
    }
    @Test fun disabledVideoGoesDirectlyToLogin() {
        assertEquals(GOOGLE_SIGN_IN, StartupSignInPolicy.stage(false, false, true, false, false))
    }
    @Test fun sessionCheckPreventsLoginFlashForSavedAccounts() {
        assertEquals(CHECKING_SESSION, StartupSignInPolicy.stage(true, true, false, false, false))
        assertEquals(FINISHED, StartupSignInPolicy.stage(true, true, true, true, false))
    }
    @Test fun notNowAllowsOfflineAccessEvenIfSessionCheckHasNotFinished() {
        assertEquals(FINISHED, StartupSignInPolicy.stage(false, false, false, false, true))
        assertEquals(FINISHED, StartupSignInPolicy.stage(true, true, true, false, true))
    }
    @Test fun successfulOAuthReturnClosesPromptWithoutReplayingIntro() {
        assertEquals(GOOGLE_SIGN_IN, StartupSignInPolicy.stage(true, true, true, false, false))
        assertEquals(FINISHED, StartupSignInPolicy.stage(true, true, true, true, false))
    }
    @Test fun cancelledOrFailedSignInLeavesRetryAndOfflinePrompt() {
        assertEquals(GOOGLE_SIGN_IN, StartupSignInPolicy.stage(true, true, true, false, false))
    }
    @Test fun skippedOrFailedVideoUsesSameCompletionPathAsPlaybackEnd() {
        assertEquals(GOOGLE_SIGN_IN, StartupSignInPolicy.stage(true, true, true, false, false))
    }
    @Test fun newColdStartOffersLoginAgainWhenSignedOut() {
        assertEquals(FINISHED, StartupSignInPolicy.stage(true, true, true, false, true))
        assertEquals(GOOGLE_SIGN_IN, StartupSignInPolicy.stage(false, false, true, false, false))
    }
    @Test fun noInternetSkipsGoogleEvenWhileSessionIsStillBeingChecked() {
        assertEquals(FINISHED, StartupSignInPolicy.stage(false, false, false, false, false, online = false))
        assertEquals(FINISHED, StartupSignInPolicy.stage(true, true, false, false, false, online = false))
    }
    @Test fun offlineStillPlaysBundledVideoBeforeContinuing() {
        assertEquals(INTRO, StartupSignInPolicy.stage(true, false, false, false, false, online = false))
    }
    @Test fun reconnectDoesNotReopenAnAlreadyDismissedOfflineStartup() {
        assertEquals(FINISHED, StartupSignInPolicy.stage(true, true, true, false, true, online = true))
    }
}
