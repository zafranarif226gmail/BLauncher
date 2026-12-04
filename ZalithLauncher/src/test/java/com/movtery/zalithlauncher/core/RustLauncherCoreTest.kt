package com.movtery.zalithlauncher.core

import com.blauncher.core.RustLauncherCore
import org.junit.Assert.*
import org.junit.Test

/** These tests load the host-built Rust cdylib and cross the real JNI boundary. */
class RustLauncherCoreTest {
    @Test fun actualNativeCoreHasExpectedAbi() {
        assertEquals(1, RustLauncherCore.abiVersion())
    }
    @Test fun rustReadsNullAndUnicodeThroughJni() {
        assertNull(RustLauncherCore.readFpsOption("# 玩家😀\nfov:0.5\n", "maxFps"))
        assertEquals("120", RustLauncherCore.readFpsOption("maxFps:60\nmaxFps:120\n", "maxFps"))
        val planned = RustLauncherCore.transformFpsOptions("# 玩家😀\nfov:0.5\n", null, null, true, 120, true)
        assertEquals("# 玩家😀\nfov:0.5\nmaxFps:120\nenableVsync:false\n", planned)
    }
    @Test fun nativeExceptionsAreCaughtAndVmKeepsWorking() {
        try {
            RustLauncherCore.transformFpsOptions("maxFps:60\n", "60\nfov:1", null, false, 60, false)
            fail("Malformed baseline must not inject another setting")
        } catch (_: IllegalStateException) { }
        try {
            RustLauncherCore.appendMeasuredFps(intArrayOf(60), 120, 0)
            fail("Invalid capacity must fail, not crash")
        } catch (_: IllegalStateException) { }
        assertEquals(1, RustLauncherCore.abiVersion())
        assertArrayEquals(intArrayOf(0), RustLauncherCore.appendMeasuredFps(intArrayOf(), 0, 15))
    }
    @Test fun nullBoundaryArgumentsDoNotReachUncheckedJniCalls() {
        try {
            RustLauncherCore.readFpsOption(null, "maxFps")
            fail("Null options must fail safely")
        } catch (_: IllegalStateException) { }
        try {
            RustLauncherCore.appendMeasuredFps(null, 60, 15)
            fail("Null history must fail safely")
        } catch (_: IllegalStateException) { }
        assertEquals(1, RustLauncherCore.abiVersion())
    }
    @Test fun boundedRustHistoryIsMeasuredNotTargetBased() {
        assertArrayEquals(intArrayOf(60, 45, 1234), RustLauncherCore.appendMeasuredFps(intArrayOf(1, 60, 45), 1234, 3))
        assertArrayEquals(intArrayOf(), RustLauncherCore.appendMeasuredFps(intArrayOf(900), -1, 15))
    }
}
