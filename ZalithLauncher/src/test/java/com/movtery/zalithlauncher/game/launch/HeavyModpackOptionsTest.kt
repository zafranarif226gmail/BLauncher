package com.movtery.zalithlauncher.game.launch

import com.blauncher.core.RustLauncherCore
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** Real filesystem transactions and actual host Rust JNI, not mocks. */
class HeavyModpackOptionsTest {
    private fun withOptions(block: (File, File) -> Unit) {
        val dir = Files.createTempDirectory("heavy-profile").toFile()
        try { block(File(dir, "options.txt"), File(dir, ".blauncher-heavy-options.txt")) }
        finally { dir.deleteRecursively() }
    }

    @Test fun disabledIsNoOpWithoutBackup() = withOptions { options, backup ->
        HeavyModpackOptions.apply(options, false)
        assertFalse(options.exists())
        assertFalse(backup.exists())
    }

    @Test fun appliesAndRestoresOnlyOwnedKeysAcrossRepeatedLaunches() = withOptions { options, backup ->
        options.writeText("# 玩家😀\nrenderDistance:16\nsimulationDistance:10\nmaxFps:144\nenableVsync:true\nmod:value:keep\n")
        HeavyModpackOptions.apply(options, true)
        val firstBackup = backup.readText()
        assertTrue(options.readText().contains("renderDistance:6\n"))
        assertTrue(options.readText().contains("simulationDistance:4\n"))
        options.appendText("soundVolume:0.5\n")
        HeavyModpackOptions.apply(options, true)
        assertEquals(firstBackup, backup.readText())
        HeavyModpackOptions.apply(options, false)
        val restored = options.readText()
        assertTrue(restored.contains("renderDistance:16\n"))
        assertTrue(restored.contains("simulationDistance:10\n"))
        assertFalse(restored.contains("graphicsMode:"))
        assertTrue(restored.contains("maxFps:144\nenableVsync:true\nmod:value:keep\n"))
        assertTrue(restored.contains("soundVolume:0.5\n"))
        assertFalse(backup.exists())
    }

    @Test fun malformedBackupDoesNotOverwriteGameOptions() = withOptions { options, backup ->
        options.writeText("renderDistance:12\n")
        backup.writeText("not a valid backup")
        try { HeavyModpackOptions.apply(options, true); fail("Corrupt backup must fail") }
        catch (_: IllegalStateException) { }
        assertEquals("renderDistance:12\n", options.readText())
        assertEquals("not a valid backup", backup.readText())
        assertFalse(File(options.parentFile, "options.txt.blauncher-tmp").exists())
    }

    @Test fun invalidNativeInputDoesNotCreateBackupOrChangeOptions() = withOptions { options, backup ->
        options.writeText("renderDistance:12\n\u0000")
        try { HeavyModpackOptions.apply(options, true); fail("Invalid options must fail") }
        catch (_: IllegalStateException) { }
        assertFalse(backup.exists())
        assertEquals("renderDistance:12\n\u0000", options.readText())
    }

    @Test fun instancesHaveIndependentBaselines() = withOptions { first, _ ->
        val secondDir = File(first.parentFile, "another").apply { mkdirs() }
        val second = File(secondDir, "options.txt").apply { writeText("renderDistance:4\n") }
        first.writeText("renderDistance:16\n")
        HeavyModpackOptions.apply(first, true)
        HeavyModpackOptions.apply(second, true)
        assertTrue(second.readText().contains("renderDistance:4\n"))
        HeavyModpackOptions.apply(first, false)
        assertTrue(first.readText().contains("renderDistance:16\n"))
        assertTrue(File(secondDir, ".blauncher-heavy-options.txt").exists())
        HeavyModpackOptions.apply(second, false)
        assertEquals("renderDistance:4\n", second.readText())
    }

    @Test fun fpsAndHeavyBackupsRestoreIndependently() = withOptions { options, backup ->
        options.writeText("renderDistance:16\nmaxFps:144\nenableVsync:true\n")
        HeavyModpackOptions.apply(options, true)
        GameFpsOptions.apply(options, true, 60, true)
        HeavyModpackOptions.apply(options, false)
        assertTrue(options.readText().contains("renderDistance:16\n"))
        assertTrue(options.readText().contains("maxFps:60\n"))
        assertTrue(options.readText().contains("enableVsync:false\n"))
        GameFpsOptions.apply(options, false, 60, false)
        assertTrue(options.readText().contains("maxFps:144\n"))
        assertTrue(options.readText().contains("enableVsync:true\n"))
        assertFalse(backup.exists())
        assertFalse(File(options.parentFile, ".blauncher-fps.properties").exists())
    }

    @Test fun heapPlannerUsesActualJniAndRecoversAfterRejectedInput() {
        assertArrayEquals(intArrayOf(512, 1488), RustLauncherCore.planHeavyHeap(4096, 8192, 2000, true))
        assertArrayEquals(intArrayOf(512, 1024), RustLauncherCore.planHeavyHeap(4096, 8192, 6000, false))
        try { RustLauncherCore.planHeavyHeap(4096, 8192, 600, true); fail("Low memory must not create a negative heap") }
        catch (_: IllegalStateException) { }
        try { RustLauncherCore.transformHeavyOptions(null, "", true); fail("Null must fail safely") }
        catch (_: IllegalStateException) { }
        try { RustLauncherCore.transformHeavyOptions("", null, true); fail("Null baseline must fail safely") }
        catch (_: IllegalStateException) { }
        assertArrayEquals(intArrayOf(256, 256), RustLauncherCore.planHeavyHeap(256, 8192, 6000, true))
    }
}
