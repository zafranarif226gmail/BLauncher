package com.movtery.zalithlauncher.utils.network

import java.net.URI
import java.net.URLEncoder
import java.io.IOException

/** API credentials must never be sent to mirrors, CDNs or HTTP endpoints. */
object CurseForgeAccess {
    fun isOfficialApi(url: String): Boolean = runCatching {
        val uri = URI(url)
        uri.scheme.equals("https", ignoreCase = true) &&
            uri.host.equals("api.curseforge.com", ignoreCase = true) &&
            (uri.port == -1 || uri.port == 443)
    }.getOrDefault(false)

    fun authorizationFailure(url: String, status: Int): Boolean =
        isOfficialApi(url) && (status == 401 || status == 403)

    /** Public browser search only. Does not call the API or send any credential. */
    fun websiteSearchUrl(category: String, query: String): String {
        val section = when (category) {
            "MOD" -> "mc-mods"
            "MOD_PACK" -> "modpacks"
            "RESOURCE_PACK" -> "texture-packs"
            "SAVES" -> "worlds"
            "SHADERS" -> "shaders"
            else -> throw IllegalArgumentException("Unknown CurseForge category")
        }
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        return "https://www.curseforge.com/minecraft/search?class=$section&search=$encoded"
    }

    fun requireKey(url: String, key: String) {
        if (isOfficialApi(url) && key.isBlank()) throw CurseForgeAuthorizationException(missingKey = true)
    }
}

/** Does not include the credential or the server response body in logs/UI. */
class CurseForgeAuthorizationException(val missingKey: Boolean = false) : IOException(
    if (missingKey) "CurseForge API access is not configured in this build."
    else "CurseForge rejected this build's API access."
)
