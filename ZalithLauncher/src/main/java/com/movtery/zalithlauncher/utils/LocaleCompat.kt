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

package com.movtery.zalithlauncher.utils

import android.content.res.Configuration
import android.os.Build
import java.util.Locale

/** Return the first configured locale without calling Android 7-only APIs on Android 5/6. */
fun Configuration.firstLocaleCompat(): Locale {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        locales.get(0)?.let { return it }
    }
    return legacyLocale()
}

@Suppress("DEPRECATION")
private fun Configuration.legacyLocale(): Locale = locale ?: Locale.getDefault()
