package com.movtery.zalithlauncher.utils.network

import org.junit.Assert.*
import org.junit.Test

class OfflinePolicyTest {
    @Test fun onlyActiveInternetValidatedNetworkIsOnline() {
        for (active in listOf(false, true)) for (internet in listOf(false, true)) for (validated in listOf(false, true)) {
            assertEquals(active && internet && validated, OfflinePolicy.hasInternet(active, internet, validated))
        }
    }
    @Test fun wifiWithoutUpstreamAndCaptivePortalAreOffline() {
        assertFalse(OfflinePolicy.hasInternet(true, true, false))
        assertFalse(OfflinePolicy.hasInternet(true, false, false))
    }
    @Test fun reconnectAndLossReturnToCorrectState() {
        assertEquals(listOf(false, true, false, true), listOf(
            OfflinePolicy.hasInternet(false, false, false), OfflinePolicy.hasInternet(true, true, true),
            OfflinePolicy.hasInternet(true, true, false), OfflinePolicy.hasInternet(true, true, true)))
    }
    @Test fun storedAccountUsesExistingOfflineLaunchPathWithoutChangingLocalAccounts() {
        assertTrue(OfflinePolicy.offlineAccount(false, false))
        assertFalse(OfflinePolicy.offlineAccount(false, true))
        assertFalse(OfflinePolicy.offlineAccount(true, false))
        assertFalse(OfflinePolicy.offlineAccount(true, true))
    }
    @Test fun offlineLaunchDoesNotScheduleOnlineIntegrityRepair() {
        assertFalse(OfflinePolicy.repairBeforeLaunch(false, false))
        assertFalse(OfflinePolicy.repairBeforeLaunch(false, true))
        assertTrue(OfflinePolicy.repairBeforeLaunch(true, false))
        assertFalse(OfflinePolicy.repairBeforeLaunch(true, true))
    }
    @Test fun onlyActualLoopbackNamesBypassInternetCheck() {
        listOf("localhost", "LOCALHOST", "127.0.0.1", "127.1.2.3", "::1", "[::1]").forEach { assertTrue(it, OfflinePolicy.isLoopback(it)) }
        listOf("localhost.evil.test", "127.0.0.1.evil.test", "127.0.0.999", "127.foo.0.1", "example.com", "128.0.0.1").forEach { assertFalse(it, OfflinePolicy.isLoopback(it)) }
    }
}
