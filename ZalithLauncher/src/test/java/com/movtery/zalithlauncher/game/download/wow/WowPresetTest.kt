package com.movtery.zalithlauncher.game.download.wow

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.file.Files

class WowPresetTest {
    @Test fun createAndPhysicsReservationsNeverReuseEachOther() {
        val root = Files.createTempDirectory("wow-presets").toFile()
        try {
            val physics = WowInstanceStore.reserve(root) { true }
            WowInstanceStore.markReady(physics.directory)
            val create = WowInstanceStore.reserve(root, WowPreset.CREATE_ONLY) { true }
            assertFalse(create.existing)
            assertNotEquals(physics.directory, create.directory)
            try {
                WowInstanceStore.markReady(create.directory)
                fail("Must not mark Create as a physics instance")
            } catch (_: IllegalStateException) { }
            WowInstanceStore.markReady(create.directory, WowPreset.CREATE_ONLY)
            assertEquals(create.directory, WowInstanceStore.reserve(root, WowPreset.CREATE_ONLY) { true }.directory)
            assertEquals(physics.directory, WowInstanceStore.reserve(root) { true }.directory)
        } finally { root.deleteRecursively() }
    }

    @Test fun choicesKeepPhysicsRequiredAndPreparationSeparate() {
        assertEquals(listOf("create"), WowPreset.CREATE_ONLY.roots.map { it.modId })
        assertFalse(WowPreset.CREATE_ONLY.physicsRequired)
        assertTrue(WowPreset.FULL_PHYSICS.physicsRequired)
        assertEquals(WowPolicy.roots, WowPreset.FULL_PHYSICS.roots)
        assertTrue(WowPolicy.preparationRoots.map { it.modId }.containsAll(listOf("create", "vs_clockwork", "trackwork", "vs_eureka", "valkyrienskies")))
        assertFalse(WowPolicy.roots.any { it.modId in listOf("trackwork", "vs_eureka") })
    }

    @Test fun compatibilityConfigCreatesSupportedSettingAndPreservesExistingContent() {
        val root = Files.createTempDirectory("wow-create-config").toFile()
        try {
            val config = WowCreateCompatibility.prepare(root)
            assertTrue(config.readText().contains("backend = \"flywheel:off\""))
            val custom = "# keep comments\nbackend = \"flywheel:off\"\nworkerThreads = 2\n[flw_backends]\nlightSmoothness = \"SMOOTH\"\n"
            config.writeText(custom)
            WowCreateCompatibility.prepare(root)
            assertEquals(custom, config.readText())
            for (invalid in listOf("backend = \"flywheel:instancing\"\n", "[flw_backends]\nbackend = \"flywheel:off\"\n", "broken = [", "x".repeat(1024 * 1024 + 1))) {
                config.writeText(invalid)
                try { WowCreateCompatibility.prepare(root); fail("Must not overwrite incompatible config") }
                catch (_: IllegalStateException) { }
                assertEquals(invalid, config.readText())
            }
        } finally { root.deleteRecursively() }
    }

    @Test fun compatibilityConfigRefusesSymlinkDirectoriesAndFiles() {
        val root = Files.createTempDirectory("wow-create-links").toFile()
        val outside = Files.createTempDirectory("wow-create-outside").toFile()
        try {
            val configDir = File(root, "config")
            Files.createSymbolicLink(configDir.toPath(), outside.toPath())
            try { WowCreateCompatibility.prepare(root); fail("Must not follow config directory link") }
            catch (_: IllegalStateException) { }
            Files.delete(configDir.toPath())
            configDir.mkdir()
            val user = File(outside, "user.toml").apply { writeText("backend = \"DEFAULT\"\n") }
            Files.createSymbolicLink(File(configDir, "flywheel-client.toml").toPath(), user.toPath())
            try { WowCreateCompatibility.prepare(root); fail("Must not follow config file link") }
            catch (_: IllegalStateException) { }
            assertEquals("backend = \"DEFAULT\"\n", user.readText())
        } finally { root.deleteRecursively(); outside.deleteRecursively() }
    }
}
