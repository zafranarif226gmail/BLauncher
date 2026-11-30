/*
 * Zalith Launcher 2
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.movtery.zalithlauncher.game.version.mod

import com.movtery.zalithlauncher.game.addons.modloader.ModLoader
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream

class PcModCompatibilityCheckerTest {
    @Test
    fun reportsMinecraftLoaderAndMissingDependencyMismatches() {
        val dir = Files.createTempDirectory("pc-mod-preflight").toFile()
        try {
            val clockwork = createMod(
                dir = dir,
                fileName = "clockwork.jar",
                id = "vs_clockwork",
                name = "Clockwork",
                version = "0.5.6"
            )

            val report = PcModCompatibilityChecker.createWarningReport(
                mods = listOf(clockwork),
                minecraftVersion = "1.19.2",
                loader = ModLoader.FABRIC,
                loaderVersion = "0.16.0",
                deviceArchitecture = "arm64",
                rendererName = "Zink"
            ) ?: error("Expected a compatibility report for Clockwork")

            assertTrue(report.contains("targets Minecraft 1.20.1, not 1.19.2"))
            assertTrue(report.contains("selected Fabric"))
            assertTrue(report.contains("missing required dependency 'valkyrienskies'"))
            assertTrue(report.contains("missing required dependency 'kelvin'"))
            assertTrue(report.contains("Renderer: Zink"))
            assertTrue(report.contains("renderer compatibility is not declared"))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun validatesDeclaredDependencyVersionRanges() {
        val dir = Files.createTempDirectory("pc-mod-dependency-check").toFile()
        try {
            val clockwork = createMod(
                dir = dir,
                fileName = "clockwork.jar",
                id = "vs_clockwork",
                name = "Clockwork",
                version = "0.5.6"
            )
            val dependencies = listOf(
                createMod(dir, "vs.jar", "valkyrienskies", "Valkyrien Skies", "2.4.11"),
                createMod(dir, "kelvin.jar", "kelvin", "Kelvin", "0.5.0"),
                createMod(dir, "create.jar", "create", "Create", "6.0.6"),
                createMod(dir, "architectury.jar", "architectury", "Architectury", "9.2.14")
            )

            val report = PcModCompatibilityChecker.createWarningReport(
                mods = listOf(clockwork) + dependencies,
                minecraftVersion = "1.20.1",
                loader = ModLoader.FORGE,
                loaderVersion = "47.4.2",
                deviceArchitecture = "arm64",
                rendererName = "MobileGlues"
            ) ?: error("Expected a compatibility report for Clockwork")

            assertTrue(report.contains("requires create >=6.0.7; found 6.0.6"))
            assertTrue(!report.contains("missing required dependency 'valkyrienskies'"))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun reportsMismatchedBundledNativeArchitectureAndSkipsDisabledMods() {
        val dir = Files.createTempDirectory("pc-mod-native-check").toFile()
        try {
            val trackworkFile = createJar(
                dir = dir,
                fileName = "trackwork.jar",
                nativeEntry = "META-INF/native/linux-x86_64/libphysics.so"
            )
            val trackwork = localMod(trackworkFile, "trackwork", "Trackwork", "1.2.4", ModLoader.FORGE)

            val report = PcModCompatibilityChecker.createWarningReport(
                mods = listOf(trackwork),
                minecraftVersion = "1.20.1",
                loader = ModLoader.FORGE,
                loaderVersion = "47.2.0",
                deviceArchitecture = "arm64",
                rendererName = "GL4ES"
            ) ?: error("Expected a compatibility report for Trackwork")
            assertTrue(report.contains("bundles x86_64 native code but this device is arm64"))

            val disabledFile = File(dir, "trackwork.jar.disabled").apply { writeText("disabled") }
            val disabledTrackwork = localMod(disabledFile, "trackwork", "Trackwork", "1.2.4", ModLoader.FORGE)
            assertNull(
                PcModCompatibilityChecker.createWarningReport(
                    mods = listOf(disabledTrackwork),
                    minecraftVersion = "1.20.1",
                    loader = ModLoader.FORGE,
                    loaderVersion = "47.2.0",
                    deviceArchitecture = "arm64",
                    rendererName = "GL4ES"
                )
            )
        } finally {
            dir.deleteRecursively()
        }
    }

    private fun createMod(
        dir: File,
        fileName: String,
        id: String,
        name: String,
        version: String,
        loader: ModLoader = ModLoader.FORGE,
        dependencies: List<ModDependency> = emptyList()
    ): LocalMod = localMod(
        file = createJar(dir, fileName),
        id = id,
        name = name,
        version = version,
        loader = loader,
        dependencies = dependencies
    )

    private fun localMod(
        file: File,
        id: String,
        name: String,
        version: String,
        loader: ModLoader,
        dependencies: List<ModDependency> = emptyList()
    ) = LocalMod(
        modFile = file,
        fileSize = file.length(),
        id = id,
        loader = loader,
        name = name,
        version = version,
        authors = emptyList(),
        dependencies = dependencies
    )

    private fun createJar(dir: File, fileName: String, nativeEntry: String? = null): File {
        val file = File(dir, fileName)
        JarOutputStream(file.outputStream()).use { jar ->
            nativeEntry?.let { path ->
                jar.putNextEntry(JarEntry(path))
                jar.write(byteArrayOf(0))
                jar.closeEntry()
            }
        }
        return file
    }
}
