package com.movtery.zalithlauncher.ui.components

import java.net.URI
import java.util.Locale

/** Navigation decisions only. Never sends requests, handles OAuth tokens or bypasses login rules. */
internal object ServerHostingPolicy {
    enum class Navigation { EMBEDDED, EXTERNAL, BLOCKED }

    fun navigation(provider: ServerHost, url: String): Navigation {
        val uri = runCatching { URI(url) }.getOrNull() ?: return Navigation.BLOCKED
        if (!uri.scheme.equals("https", ignoreCase = true) || uri.host.isNullOrBlank() ||
            uri.rawUserInfo != null || uri.port !in listOf(-1, 443)) return Navigation.BLOCKED
        val host = uri.host.lowercase(Locale.ROOT)
        val root = URI(provider.url).host.removePrefix("www.")
        return if (host == root || host.endsWith(".$root")) Navigation.EMBEDDED else Navigation.EXTERNAL
    }

    /** Do not put query strings, fragments, login codes or tokens into the app toolbar. */
    fun originLabel(url: String): String = runCatching {
        val uri = URI(url)
        if (uri.scheme.equals("https", true) && uri.host != null && uri.rawUserInfo == null) {
            "https://${uri.host.lowercase(Locale.ROOT)}"
        } else ""
    }.getOrDefault("")
}
