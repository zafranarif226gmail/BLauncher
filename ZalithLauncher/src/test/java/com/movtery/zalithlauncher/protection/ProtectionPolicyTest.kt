package com.movtery.zalithlauncher.protection

import org.junit.Assert.*
import org.junit.Test

class ProtectionPolicyTest {
    @Test fun storageReservesSpaceIncludingIncomingWrites() {
        assertTrue(ProtectionPolicy.storageBlocked(512 * ProtectionPolicy.MIB, 1, 512))
        assertFalse(ProtectionPolicy.storageBlocked(513 * ProtectionPolicy.MIB, ProtectionPolicy.MIB, 512))
        assertTrue(ProtectionPolicy.storageBlocked(0, 0, 512))
    }
    @Test fun lowBatteryOnlyBlocksWhenUnplugged() {
        assertNotNull(ProtectionPolicy.workloadWarning(10, false, 30f, 0))
        assertNull(ProtectionPolicy.workloadWarning(10, true, 30f, 0))
    }
    @Test fun missingSensorsAreNotInvented() {
        assertNull(ProtectionPolicy.workloadWarning(null, false, null, null))
    }
    @Test fun highTemperatureOrSevereThermalsBlock() {
        assertNotNull(ProtectionPolicy.workloadWarning(100, true, 45f, 0))
        assertNotNull(ProtectionPolicy.workloadWarning(100, true, null, 3))
        assertNull(ProtectionPolicy.workloadWarning(100, true, 44f, 2))
    }
}
