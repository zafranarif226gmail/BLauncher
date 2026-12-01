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

package com.movtery.zalithlauncher.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.navigation3.runtime.NavKey
import com.movtery.zalithlauncher.ui.AndroidStringText
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

interface TitledNavKey: NavKey {
    val title: AndroidStringText?
        get() = null
}

private val titledNavBackStackSerializer =
    NavBackStackSerializer<TitledNavKey>(NavKeySerializer<TitledNavKey>())

private val titledNavBackStackSaver = Saver<NavBackStack<TitledNavKey>, String>(
    save = { Json.encodeToString(titledNavBackStackSerializer, it) },
    restore = { encoded -> Json.decodeFromString(titledNavBackStackSerializer, encoded) },
)

@Composable
fun rememberTitledNavBackStack(vararg elements: TitledNavKey): NavBackStack<TitledNavKey> =
    rememberSaveable(saver = titledNavBackStackSaver) {
        NavBackStack(*elements)
    }