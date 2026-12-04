package com.movtery.zalithlauncher.game.launch

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class GameFpsOptionsTest {
    @get:Rule val directory = TemporaryFolder()
    private fun options(text: String): File = File(directory.newFolder(), "options.txt").apply { writeText(text) }
    @Test fun changesRealFileAndPreservesOtherOptions() {
        val file = options("maxFps:60\nenableVsync:true\nfov:0.5\n")
        GameFpsOptions.apply(file, true, 900, true)
        assertTrue(file.readLines().containsAll(listOf("maxFps:900", "enableVsync:false", "fov:0.5")))
    }
    @Test fun disablingRestoresOriginalNotMostRecentOverride() {
        val file = options("maxFps:144\nenableVsync:true\n")
        GameFpsOptions.apply(file, true, 900, true)
        GameFpsOptions.apply(file, true, 120, true)
        GameFpsOptions.apply(file, false, 120, true)
        assertEquals(listOf("maxFps:144", "enableVsync:true"), file.readLines())
        assertFalse(File(file.parentFile, ".blauncher-fps.properties").exists())
    }
    @Test fun handlesAbsentOptionsWithoutInventingOriginalValues() {
        val file = options("soundCategory_master:0.8\n")
        GameFpsOptions.apply(file, true, 30, true)
        GameFpsOptions.apply(file, false, 30, true)
        assertEquals(listOf("soundCategory_master:0.8"), file.readLines())
    }
    @Test fun targetsAreClampedAndVsyncCanBeRestoredWhileEnabled() {
        val file = options("enableVsync:true\n")
        GameFpsOptions.apply(file, true, 0, true)
        assertTrue(file.readLines().contains("maxFps:1"))
        GameFpsOptions.apply(file, true, 1000, false)
        assertTrue(file.readLines().containsAll(listOf("maxFps:900", "enableVsync:true")))
    }
    @Test fun disabledWithoutBackupLeavesFileUntouched() {
        val file = options("maxFps:75\n")
        GameFpsOptions.apply(file, false, 900, true)
        assertEquals("maxFps:75\n", file.readText())
    }
    @Test fun eachGameKeepsItsOwnOriginalOptions() {
        val first = options("maxFps:30\n")
        val second = options("maxFps:144\n")
        GameFpsOptions.apply(first, true, 900, false)
        GameFpsOptions.apply(second, true, 900, false)
        GameFpsOptions.apply(first, false, 900, false)
        assertTrue(first.readLines().contains("maxFps:30"))
        assertTrue(second.readLines().contains("maxFps:900"))
    }
    @Test fun rustAdapterRestoresExistingJavaPropertiesBackup() {
        val file = options("maxFps:900\nenableVsync:false\nfov:0.5\n")
        val backup = File(file.parentFile, ".blauncher-fps.properties")
        val legacy = java.util.Properties().apply {
            setProperty("format", "1")
            setProperty("maxFps", "144")
            setProperty("enableVsync", "true")
        }
        backup.outputStream().use { legacy.store(it, "Prior Kotlin build") }
        GameFpsOptions.apply(file, false, 900, true)
        assertEquals(listOf("fov:0.5", "maxFps:144", "enableVsync:true"), file.readLines())
        assertFalse(backup.exists())
    }
    @Test fun badLegacyBackupDoesNotOverwriteGameOptions() {
        val file = options("maxFps:900\nfov:0.5\n")
        val before = file.readText()
        val backup = File(file.parentFile, ".blauncher-fps.properties")
        val bad = java.util.Properties().apply {
            setProperty("format", "1")
            setProperty("maxFps", "60\nfov:1")
        }
        backup.outputStream().use { bad.store(it, "Invalid baseline") }
        try {
            GameFpsOptions.apply(file, false, 60, false)
            fail("Unsafe baseline must fail before writing options")
        } catch (_: IllegalStateException) { }
        assertEquals(before, file.readText())
        assertTrue(backup.exists())
    }
}
