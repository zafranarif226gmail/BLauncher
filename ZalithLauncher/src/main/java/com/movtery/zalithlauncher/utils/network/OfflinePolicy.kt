package com.movtery.zalithlauncher.utils.network

import java.io.IOException

/** Android validation distinguishes usable internet from Wi-Fi with no upstream/captive portals. */
object OfflinePolicy {
    fun hasInternet(activeNetwork: Boolean, internetCapability: Boolean, validated: Boolean) =
        activeNetwork && internetCapability && validated

    fun isLoopback(host: String) = host.equals("localhost", true) || host == "::1" ||
        host == "[::1]" || host.split('.').let { parts ->
            parts.size == 4 && parts[0] == "127" && parts.all { it.toIntOrNull()?.let { n -> n in 0..255 } == true }
        }

    fun offlineAccount(online: Boolean, localAccount: Boolean) = !online && !localAccount
    fun repairBeforeLaunch(online: Boolean, skipIntegrityCheck: Boolean) = online && !skipIntegrityCheck
}

class OfflineModeException : IOException(
    "Offline mode: this feature needs internet. Installed games with all required files, settings and local ZIP backups remain available. Reconnect and try again."
)
