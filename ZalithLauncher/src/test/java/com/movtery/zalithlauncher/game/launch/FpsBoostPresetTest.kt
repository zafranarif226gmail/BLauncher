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
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.movtery.zalithlauncher.game.launch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class FpsBoostPresetTest {
    @Test
    fun lowersRecognizedGraphicsOptionsAndKeepsOtherValues() {
        val original = listOf(
            "renderDistance:12",
            "viewDistance:12",
            "simulationDistance:10",
            "particles:2",
            "clouds:fancy",
            "graphics:fabulous",
            "fancyGraphics:true",
            "entityShadows:true",
            "enableVsync:true",
            "ao:2",
            "entityDistanceScaling:1.0",
            "biomeBlendRadius:2",
            "mipmapLevels:4",
            "maxFps:144",
            "key_key.forward:key.keyboard.w",
            "unknown-option:keep-me"
        ).joinToString("\n") + "\n"

        val optimized = FpsBoostPreset.optimizeOptionsText(original)

        assertEquals(
            listOf(
                "renderDistance:4",
                "viewDistance:4",
                "simulationDistance:5",
                "particles:0",
                "clouds:off",
                "graphics:fast",
                "fancyGraphics:false",
                "entityShadows:false",
                "enableVsync:false",
                "ao:0",
                "entityDistanceScaling:0.5",
                "biomeBlendRadius:0",
                "mipmapLevels:0",
                "maxFps:144",
                "key_key.forward:key.keyboard.w",
                "unknown-option:keep-me",
                ""
            ).joinToString("\n"),
            optimized
        )
    }

    @Test
    fun adaptsBooleanAndEnumOptionFormats() {
        val original = "graphics:1\nclouds:true\nao:true\nparticles:minimal"

        assertEquals(
            "graphics:0\nclouds:false\nao:false\nparticles:minimal",
            FpsBoostPreset.optimizeOptionsText(original)
        )
    }

    @Test
    fun applyKeepsFirstBackupAndRestoreReturnsExactOriginal() {
        val gameDir = Files.createTempDirectory("fps-boost-test").toFile()
        try {
            val options = File(gameDir, "options.txt")
            val original = "renderDistance:12\nmaxFps:90\n"
            options.writeText(original)

            FpsBoostPreset.apply(gameDir, gameDir)
            assertTrue(FpsBoostPreset.hasBackup(gameDir))
            assertTrue(options.readText().contains("renderDistance:4"))

            options.writeText("renderDistance:8\nmaxFps:120\n")
            FpsBoostPreset.apply(gameDir, gameDir)
            FpsBoostPreset.restore(gameDir, gameDir)

            assertEquals(original, options.readText())
            assertFalse(FpsBoostPreset.hasBackup(gameDir))
        } finally {
            gameDir.deleteRecursively()
        }
    }

    @Test
    fun refusesToChangeOptionsWhileTheVersionIsRunning() {
        val gameDir = Files.createTempDirectory("fps-boost-test").toFile()
        try {
            val options = File(gameDir, "options.txt")
            val original = "renderDistance:12\n"
            options.writeText(original)

            GameSessionState.onGameStarted(gameDir, gameDir)
            try {
                assertFalse(FpsBoostPreset.canApply(gameDir, gameDir))
                try {
                    FpsBoostPreset.apply(gameDir, gameDir)
                    throw AssertionError("Expected an active game session to block the settings update")
                } catch (expected: IllegalStateException) {
                    assertEquals(original, options.readText())
                }
            } finally {
                GameSessionState.onGameStopped(gameDir)
            }
        } finally {
            gameDir.deleteRecursively()
        }
    }

    @Test
    fun refusesToApplyWhenOptionsFileDoesNotExist() {
        val gameDir = Files.createTempDirectory("fps-boost-test").toFile()
        try {
            FpsBoostPreset.apply(gameDir, gameDir)
        } catch (expected: IllegalStateException) {
            assertFalse(FpsBoostPreset.hasBackup(gameDir))
            return
        } finally {
            gameDir.deleteRecursively()
        }

        throw AssertionError("Expected apply to require an existing options.txt")
    }
}
