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

package com.movtery.zalithlauncher.ui.base

import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.NavigationEventInputHandler

/**
 * Supplies the Navigation3 event owner that Activity 1.11 does not provide, while keeping the
 * app's API 21-compatible Activity dependency. System back and predictive-back events are bridged
 * through Activity's existing OnBackPressedDispatcher.
 */
internal class CompatNavigationEventDispatcherOwner(
    private val activity: ComponentActivity
) : NavigationEventDispatcherOwner {
    private lateinit var backCallback: OnBackPressedCallback
    private val inputHandler: NavigationEventInputHandler

    override val navigationEventDispatcher: NavigationEventDispatcher

    init {
        navigationEventDispatcher = NavigationEventDispatcher {
            // Let any existing Activity callback or the Activity's default back behavior run when
            // no Navigation3 destination can handle back. Disable this bridge while redispatching
            // so the same event is not sent to this dispatcher recursively.
            backCallback.isEnabled = false
            try {
                activity.onBackPressedDispatcher.onBackPressed()
            } finally {
                backCallback.isEnabled = true
            }
        }
        inputHandler = NavigationEventInputHandler(navigationEventDispatcher)

        backCallback = object : OnBackPressedCallback(true) {
            override fun handleOnBackStarted(backEvent: BackEventCompat) {
                inputHandler.handleOnStarted(backEvent.toNavigationEvent())
            }

            override fun handleOnBackProgressed(backEvent: BackEventCompat) {
                inputHandler.handleOnProgressed(backEvent.toNavigationEvent())
            }

            override fun handleOnBackCancelled() {
                inputHandler.handleOnCancelled()
            }

            override fun handleOnBackPressed() {
                inputHandler.handleOnCompleted()
            }
        }
        activity.onBackPressedDispatcher.addCallback(activity, backCallback)
    }

    fun dispose() {
        backCallback.remove()
        navigationEventDispatcher.dispose()
    }

    private fun BackEventCompat.toNavigationEvent() = NavigationEvent(
        touchX = touchX,
        touchY = touchY,
        progress = progress,
        swipeEdge = swipeEdge
    )
}
