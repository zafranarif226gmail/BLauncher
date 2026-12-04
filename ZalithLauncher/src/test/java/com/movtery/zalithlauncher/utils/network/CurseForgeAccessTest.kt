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
}
