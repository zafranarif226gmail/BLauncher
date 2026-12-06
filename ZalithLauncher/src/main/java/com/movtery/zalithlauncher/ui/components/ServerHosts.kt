package com.movtery.zalithlauncher.ui.components

/** Official hosting entry points only. No hosting API, credentials or local server process. */
internal enum class ServerHost(val displayName: String, val url: String) {
    ATERNOS("Aternos", "https://aternos.org/servers/"),
    MCSERVERHOST("MCServerHost", "https://www.mcserverhost.com/create-free-server"),
    APECT("Apect", "https://www.apect.net")
}
