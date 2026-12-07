package com.movtery.zalithlauncher.setting

/** Fork-specific keys are unchanged so existing settings survive the upstream registry split. */
object BLauncherSettings : SettingsRegistry() {
    val startupIntro = boolSetting("startupIntro", true)
    val providerIntros = boolSetting("providerIntros", true)
    val heavyModpackProfile = boolSetting("heavyModpackProfile", false)
    val phoneProtection = boolSetting("phoneProtection", true)
    val storageReserveMb = intSetting("storageReserveMb", 512, 256..4096)
    val disableVsyncForFps = boolSetting("disableVsyncForFps", false)
    val applyFpsLimit = boolSetting("applyFpsLimit", false)
    val gameFpsLimit = intSetting("gameFpsLimit", 60, 1..900)
}
