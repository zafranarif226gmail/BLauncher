package com.movtery.zalithlauncher.ui.components

import org.junit.Assert.*
import org.junit.Test

class ServerHostingPolicyTest {
    @Test fun apectUsesItsOwnHttpsDomainBoundary() {
        for (url in listOf("https://www.apect.net", "https://apect.net/", "https://panel.apect.net/dashboard")) {
            assertEquals(url, ServerHostingPolicy.Navigation.EMBEDDED, ServerHostingPolicy.navigation(ServerHost.APECT, url))
        }
        for (url in listOf("https://apect.net.example.com/", "https://notapect.net/", ServerHost.ATERNOS.url, ServerHost.MCSERVERHOST.url)) {
            assertEquals(url, ServerHostingPolicy.Navigation.EXTERNAL, ServerHostingPolicy.navigation(ServerHost.APECT, url))
        }
        for (url in listOf("http://www.apect.net/", "https://user@www.apect.net/", "https://apect.net:8443/")) {
            assertEquals(url, ServerHostingPolicy.Navigation.BLOCKED, ServerHostingPolicy.navigation(ServerHost.APECT, url))
        }
        assertEquals("https://www.apect.net", ServerHostingPolicy.originLabel("https://www.apect.net/callback?code=fixture#token"))
    }

    @Test fun providerPagesAndTheirSubdomainsStayInsideTheApp() {
        for (url in listOf("https://aternos.org/servers/", "https://aternos.org/server/", "https://www.aternos.org/", "https://support.aternos.org/", "https://ATERNOS.ORG:443/")) {
            assertEquals(url, ServerHostingPolicy.Navigation.EMBEDDED, ServerHostingPolicy.navigation(ServerHost.ATERNOS, url))
        }
        assertEquals(ServerHostingPolicy.Navigation.EMBEDDED,
            ServerHostingPolicy.navigation(ServerHost.MCSERVERHOST, "https://panel.mcserverhost.com/server/test"))
    }

    @Test fun googleAndOtherSitesAreNotLoadedAsTrustedEmbeddedProviderPages() {
        for (url in listOf("https://accounts.google.com/o/oauth2/auth?state=fixture", "https://aternos.org.example.com/", "https://notaternos.org/", "https://www.mcserverhost.com/")) {
            assertEquals(url, ServerHostingPolicy.Navigation.EXTERNAL, ServerHostingPolicy.navigation(ServerHost.ATERNOS, url))
        }
    }

    @Test fun unsafeSchemesCredentialsPortsAndMalformedNavigationAreBlocked() {
        for (url in listOf("http://aternos.org/", "javascript:alert(1)", "file:///sdcard/private", "content://private", "intent://aternos.org/", "data:text/html,test", "https://attacker@aternos.org/", "https://aternos.org:8443/", "not a url", "//aternos.org/", "https:///broken")) {
            assertEquals(url, ServerHostingPolicy.Navigation.BLOCKED, ServerHostingPolicy.navigation(ServerHost.ATERNOS, url))
        }
    }

    @Test fun toolbarNeverDisplaysLoginCodesQueryValuesOrFragments() {
        assertEquals("https://aternos.org", ServerHostingPolicy.originLabel("https://aternos.org/callback?code=fixture-code&state=fixture-state#fixture-token"))
        assertEquals("", ServerHostingPolicy.originLabel("file:///sdcard/private"))
        assertEquals("", ServerHostingPolicy.originLabel("https://user:password@aternos.org/"))
        assertEquals("", ServerHostingPolicy.originLabel("not a url"))
    }
}
