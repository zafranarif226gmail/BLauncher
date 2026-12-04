package com.movtery.zalithlauncher.utils.network

import org.junit.Assert.*
import org.junit.Test

class CurseForgeAccessTest {
    @Test fun onlyOfficialHttpsApiReceivesCredential() {
        assertTrue(CurseForgeAccess.isOfficialApi("https://api.curseforge.com/v1/mods/search"))
        assertTrue(CurseForgeAccess.isOfficialApi("https://API.CURSEFORGE.COM:443/v1/mods"))
        for (url in listOf("http://api.curseforge.com/v1", "https://api.curseforge.com:8443/v1",
            "https://api.curseforge.com.evil.example/v1", "https://evil.example/api.curseforge.com",
            "https://api.curseforge.com@evil.example/v1", "https://media.forgecdn.net/file.jar",
            "https://mod.mcimirror.top/curseforge/v1", "not a URL")) {
            assertFalse(url, CurseForgeAccess.isOfficialApi(url))
        }
    }
    @Test fun missingKeyIsActionableAndContainsNoSecret() {
        for (key in listOf("", "  ", "\n")) {
            try {
                CurseForgeAccess.requireKey("https://api.curseforge.com/v1/mods/search", key)
                fail("Expected missing-key exception")
            } catch (error: CurseForgeAuthorizationException) {
                assertTrue(error.missingKey)
            }
        }
    }
    @Test fun configuredKeyAndOtherProvidersAreNotBlocked() {
        CurseForgeAccess.requireKey("https://api.curseforge.com/v1/mods", "test-not-a-real-key")
        CurseForgeAccess.requireKey("https://api.modrinth.com/v2/search", "")
        CurseForgeAccess.requireKey("https://mod.mcimirror.top/curseforge/v1/mods", "")
    }
    @Test fun onlyOfficialAuthResponsesAreClassifiedAsCredentialErrors() {
        val official = "https://api.curseforge.com/v1/mods/search"
        assertTrue(CurseForgeAccess.authorizationFailure(official, 401))
        assertTrue(CurseForgeAccess.authorizationFailure(official, 403))
        for (status in listOf(200, 404, 429, 500, 503)) {
            assertFalse(CurseForgeAccess.authorizationFailure(official, status))
        }
        assertFalse(CurseForgeAccess.authorizationFailure("https://api.modrinth.com/v2/search", 403))
        assertFalse(CurseForgeAccess.authorizationFailure("https://media.forgecdn.net/file.jar", 403))
    }
    @Test fun rejectedAccessIsDistinctFromMissingKey() {
        assertFalse(CurseForgeAuthorizationException().missingKey)
    }
    @Test fun browserSearchKeepsCategoryAndEncodesQuery() {
        val categories = mapOf("MOD" to "mc-mods", "MOD_PACK" to "modpacks",
            "RESOURCE_PACK" to "texture-packs", "SAVES" to "worlds", "SHADERS" to "shaders")
        categories.forEach { (category, section) ->
            val uri = java.net.URI(CurseForgeAccess.websiteSearchUrl(category, "  sodium & iris #?/中文  "))
            assertEquals("https", uri.scheme)
            assertEquals("www.curseforge.com", uri.host)
            assertEquals("/minecraft/search", uri.path)
            assertEquals("class=$section&search=sodium+%26+iris+%23%3F%2F%E4%B8%AD%E6%96%87", uri.rawQuery)
            assertNull(uri.fragment)
            assertNull(uri.userInfo)
            assertFalse(CurseForgeAccess.isOfficialApi(uri.toString()))
        }
    }
    @Test fun browserSearchRejectsUnknownCategoriesAndCannotChangeDestination() {
        try {
            CurseForgeAccess.websiteSearchUrl("https://evil.example", "test")
            fail("Unknown category must not become a URL")
        } catch (_: IllegalArgumentException) { }
        val uri = java.net.URI(CurseForgeAccess.websiteSearchUrl("MOD", "https://evil.example/?key=x&class=worlds"))
        assertEquals("www.curseforge.com", uri.host)
        assertTrue(uri.rawQuery.startsWith("class=mc-mods&search="))
        assertFalse(uri.rawQuery.contains("&class=worlds"))
        assertEquals("class=worlds&search=", java.net.URI(CurseForgeAccess.websiteSearchUrl("SAVES", " ")).rawQuery)
    }
}
