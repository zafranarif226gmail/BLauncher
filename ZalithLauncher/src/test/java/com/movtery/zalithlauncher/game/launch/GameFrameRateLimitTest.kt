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

package com.movtery.zalithlauncher.game.launch

import org.junit.Assert.assertEquals
import org.junit.Test

class GameFrameRateLimitTest {
    @Test
    fun android11AndEarlierUseThe900FpsCeiling() {
        assertEquals(900, GameFrameRateLimit.maximumForApiLevel(30))
        assertEquals(900, GameFrameRateLimit.resolveForLaunch(true, 1209, 30))
    }

    @Test
    fun android12AndLaterAllowThe1209FpsCeiling() {
        assertEquals(1209, GameFrameRateLimit.maximumForApiLevel(31))
        assertEquals(1209, GameFrameRateLimit.resolveForLaunch(true, 1209, 31))
    }

    @Test
    fun enabledLimitIsClampedToTheSupportedRange() {
        assertEquals(1, GameFrameRateLimit.resolveForLaunch(true, Int.MIN_VALUE, 31))
        assertEquals(900, GameFrameRateLimit.resolveForLaunch(true, 901, 30))
    }

    @Test
    fun disabledLimitLeavesTheNativeRendererUncapped() {
        assertEquals(0, GameFrameRateLimit.resolveForLaunch(false, 1209, 31))
    }
}
