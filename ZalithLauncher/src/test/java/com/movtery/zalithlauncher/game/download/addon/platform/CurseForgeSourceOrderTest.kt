/*
 * Zalith Launcher 2
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.movtery.zalithlauncher.game.download.addon.platform

import com.movtery.zalithlauncher.game.addons.mirror.MirrorPriority
import org.junit.Assert.assertEquals
import org.junit.Test

class CurseForgeSourceOrderTest {
    @Test
    fun nonMainlandUsesMirrorFirstWhenOfficialKeyIsMissing() {
        val result = orderCurseForgeSources(
            official = "official",
            mirror = "mirror",
            priority = MirrorPriority.OFFICIAL,
            mainland = false,
            hasOfficialApiKey = false
        )

        assertEquals(listOf("mirror", "official"), result)
    }

    @Test
    fun nonMainlandUsesOfficialApiThenMirrorFallbackWhenKeyIsPresent() {
        val result = orderCurseForgeSources(
            official = "official",
            mirror = "mirror",
            priority = MirrorPriority.OFFICIAL,
            mainland = false,
            hasOfficialApiKey = true
        )

        assertEquals(listOf("official", "mirror"), result)
    }

    @Test
    fun mainlandOfficialPreferenceRemainsOfficialOnly() {
        val result = orderCurseForgeSources(
            official = "official",
            mirror = "mirror",
            priority = MirrorPriority.OFFICIAL,
            mainland = true,
            hasOfficialApiKey = false
        )

        assertEquals(listOf("official"), result)
    }

    @Test
    fun mainlandMirrorFirstRetainsMirrorPriority() {
        val result = orderCurseForgeSources(
            official = "official",
            mirror = "mirror",
            priority = MirrorPriority.MIRROR_FIRST,
            mainland = true,
            hasOfficialApiKey = true
        )

        assertEquals(listOf("mirror", "official"), result)
    }
}
