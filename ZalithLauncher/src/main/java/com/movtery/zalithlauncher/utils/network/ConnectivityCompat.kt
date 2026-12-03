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

package com.movtery.zalithlauncher.utils.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.os.Build

/** The class-based Context.getSystemService overload is only available from API 23. */
internal fun Context.connectivityManagerCompat(): ConnectivityManager? =
    getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

/** Resolve the active network on API 21-22 without ConnectivityManager.activeNetwork. */
internal fun ConnectivityManager.activeNetworkCompat(): Network? {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) return activeNetwork

    val activeInfo = activeNetworkInfo ?: return null
    if (!activeInfo.isConnected) return null

    return allNetworks.firstOrNull { network ->
        val info = getNetworkInfo(network)
        info?.isConnected == true && info.type == activeInfo.type
    }
}
