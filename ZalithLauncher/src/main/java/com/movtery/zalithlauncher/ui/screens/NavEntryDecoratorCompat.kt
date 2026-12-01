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
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.movtery.zalithlauncher.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator as rememberLegacyViewModelDecorator
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.runtime.SavedStateNavEntryDecorator

/**
 * The API-21-compatible Lifecycle Navigation3 adapter exposes its decorator for [Any] keys.
 * Its implementation scopes ViewModels using each entry's content key, so adapt the Kotlin type
 * for the typed Navigation3 back stacks used by BLauncher.
 */
@Composable
@Suppress("UNCHECKED_CAST")
fun <T : Any> rememberViewModelStoreNavEntryDecorator(): NavEntryDecorator<T> =
    rememberLegacyViewModelDecorator() as NavEntryDecorator<T>

/**
 * Adapt Navigation3's untyped saveable-state decorator to the entry key type used by BLauncher.
 * Pass a shared holder when nested navigation state is owned by an outer key.
 */
@Composable
@Suppress("UNCHECKED_CAST")
fun <T : Any> rememberSaveableStateHolderNavEntryDecorator(
    saveableStateHolder: SaveableStateHolder? = null,
): NavEntryDecorator<T> {
    val holder = saveableStateHolder ?: rememberSaveableStateHolder()
    return remember(holder) {
        SavedStateNavEntryDecorator(holder) as NavEntryDecorator<T>
    }
}
