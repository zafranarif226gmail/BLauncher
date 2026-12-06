package com.movtery.zalithlauncher.ui.components

import java.net.URI
import org.junit.Assert.*
import org.junit.Test

class ServerHostsTest {
    @Test fun exactlyTheTwoRequestedHostingServicesAreOffered() {
        assertEquals(listOf("Aternos", "MCServerHost"), ServerHost.entries.map { it.displayName })
        assertEquals("https://aternos.org/servers/", ServerHost.ATERNOS.url)
        assertEquals("https://www.mcserverhost.com/create-free-server", ServerHost.MCSERVERHOST.url)
    }

    @Test fun destinationsAreHttpsAndContainNoEmbeddedCredentialsOrTracking() {
        val expectedHosts = setOf("aternos.org", "www.mcserverhost.com")
        ServerHost.entries.forEach { host ->
            val uri = URI(host.url)
            assertEquals("https", uri.scheme)
            assertTrue(uri.host in expectedHosts)
            assertNull(uri.userInfo)
            assertNull(uri.query)
            assertNull(uri.fragment)
            assertEquals(-1, uri.port)
        }
    }
}
