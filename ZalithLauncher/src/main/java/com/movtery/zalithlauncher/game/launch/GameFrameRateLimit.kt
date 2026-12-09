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

/**
 * Limits GLFW swap submissions in the native renderer bridge. This is a cap, not a promise that
 * the device can render at the requested rate: Minecraft's own limit, VSync, the display, and the
 * GPU can all result in a lower effective frame rate.
 */
object GameFrameRateLimit {
    const val ENVIRONMENT_VARIABLE = "ZALITH_FPS_LIMIT"
    const val MIN_FPS = 1
    const val MAX_FPS_BEFORE_ANDROID_12 = 900
    const val MAX_FPS_ANDROID_12_AND_NEWER = 1209
    private const val ANDROID_12_API_LEVEL = 31

    fun maximumForApiLevel(apiLevel: Int): Int =
        if (apiLevel >= ANDROID_12_API_LEVEL) MAX_FPS_ANDROID_12_AND_NEWER
        else MAX_FPS_BEFORE_ANDROID_12

    /** Returns zero when the launcher cap is disabled; native code treats zero as no extra cap. */
    fun resolveForLaunch(enabled: Boolean, requestedFps: Int, apiLevel: Int): Int {
        if (!enabled) return 0
        return requestedFps.coerceIn(MIN_FPS, maximumForApiLevel(apiLevel))
    }
}
