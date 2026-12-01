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

package com.movtery.zalithlauncher.cloud

import android.net.Uri
import com.movtery.zalithlauncher.BuildConfig
import java.io.IOException

/** Dropbox's app key is a public client identifier; access and refresh tokens remain device-local. */
object CloudConfig {
    const val APP_FOLDER_ROOT = "/BLauncher"
    const val SNAPSHOTS_DIRECTORY = "$APP_FOLDER_ROOT/snapshots"
    const val MANIFESTS_DIRECTORY = "$APP_FOLDER_ROOT/manifests"
    const val OBJECTS_DIRECTORY = "$APP_FOLDER_ROOT/objects"

    const val API_BASE_URL = "https://api.dropboxapi.com"
    const val CONTENT_BASE_URL = "https://content.dropboxapi.com"
    const val AUTHORIZE_URL = "https://www.dropbox.com/oauth2/authorize"
    const val TOKEN_URL = "$API_BASE_URL/oauth2/token"

    const val REQUIRED_SCOPES = "account_info.read files.metadata.read files.content.read files.content.write"

    val appKey: String
        get() = BuildConfig.DROPBOX_APP_KEY.trim()

    val redirectUri: String
        get() = BuildConfig.DROPBOX_REDIRECT_URI.trim()

    val isConfigured: Boolean
        get() {
            if (!APP_KEY_PATTERN.matches(appKey)) return false
            val redirect = Uri.parse(redirectUri)
            return redirect.scheme == "db-$appKey" && redirect.host == "2" && redirect.path == "/token"
        }

    fun requireConfigured() {
        if (!isConfigured) {
            throw IOException("Dropbox cloud backup is not configured in this build. Add the Dropbox app key and enable the required Dropbox API scopes.")
        }
    }

    fun apiEndpoint(path: String): String {
        requireConfigured()
        require(path.startsWith("/2/")) { "Dropbox API paths must start with '/2/'." }
        return API_BASE_URL + path
    }

    fun contentEndpoint(path: String): String {
        requireConfigured()
        require(path.startsWith("/2/")) { "Dropbox content API paths must start with '/2/'." }
        return CONTENT_BASE_URL + path
    }

    private val APP_KEY_PATTERN = Regex("[A-Za-z0-9]{10,64}")
}
