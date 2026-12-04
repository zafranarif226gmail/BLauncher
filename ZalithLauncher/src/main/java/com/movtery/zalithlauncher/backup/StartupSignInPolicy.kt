package com.movtery.zalithlauncher.backup

/** Ordering is independent of OAuth/network availability: offline access is always optional. */
object StartupSignInPolicy {
    enum class Stage { INTRO, CHECKING_SESSION, GOOGLE_SIGN_IN, FINISHED }

    fun stage(introEnabled: Boolean, introFinished: Boolean, sessionChecked: Boolean,
              signedIn: Boolean, dismissed: Boolean): Stage = when {
        introEnabled && !introFinished -> Stage.INTRO
        dismissed -> Stage.FINISHED
        !sessionChecked -> Stage.CHECKING_SESSION
        signedIn -> Stage.FINISHED
        else -> Stage.GOOGLE_SIGN_IN
    }
}
