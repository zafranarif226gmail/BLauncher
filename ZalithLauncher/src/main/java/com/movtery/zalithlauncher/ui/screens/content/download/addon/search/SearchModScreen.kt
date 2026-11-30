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

package com.movtery.zalithlauncher.ui.screens.content.download.addon.search

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.movtery.zalithlauncher.game.download.addon.platform.Platform
import com.movtery.zalithlauncher.game.download.addon.platform.PlatformClasses
import com.movtery.zalithlauncher.game.download.addon.platform.PlatformSearchData
import com.movtery.zalithlauncher.game.download.addon.platform.curseforge.models.CurseForgeModCategory
import com.movtery.zalithlauncher.game.download.addon.platform.curseforge.models.curseForgeModLoaderFilters
import com.movtery.zalithlauncher.game.download.addon.platform.modrinth.models.ModrinthFeatures
import com.movtery.zalithlauncher.game.download.addon.platform.modrinth.models.ModrinthModCategory
import com.movtery.zalithlauncher.game.download.addon.platform.modrinth.models.modrinthModLoaderFilters
import com.movtery.zalithlauncher.game.version.mod.InstalledMod
import com.movtery.zalithlauncher.setting.MiscSettings
import com.movtery.zalithlauncher.ui.components.AddonPlatformIntroVideoDialog
import com.movtery.zalithlauncher.ui.screens.NormalNavKey
import com.movtery.zalithlauncher.ui.screens.TitledNavKey

@Composable
fun SearchModScreen(
    mainScreenKey: TitledNavKey?,
    downloadScreenKey: TitledNavKey?,
    downloadModScreenKey: TitledNavKey,
    downloadModScreenCurrentKey: TitledNavKey?,
    onPlatformChange: (Platform) -> Unit = {},
    installedInfo: ((Platform, projectId: String) -> InstalledMod?)? = null,
    swapToDownload: (Platform, projectId: String, iconUrl: String?) -> Unit = { _, _, _ -> },
    onQuickDownload: ((PlatformSearchData) -> Unit)? = null,
) {
    val initialPlatform = remember {
        MiscSettings.searchModPlatform.getValue()
    }
    var introPlatform by remember { mutableStateOf<Platform?>(null) }

    fun maybeShowPlatformIntro(platform: Platform) {
        val autoShowEnabled = when (platform) {
            Platform.MODRINTH -> MiscSettings.showModrinthIntroVideo.getValue()
            Platform.CURSEFORGE -> MiscSettings.showCurseForgeIntroVideo.getValue()
        }
        val alreadyShown = when (platform) {
            Platform.MODRINTH -> MiscSettings.hasShownModrinthIntroVideo.getValue()
            Platform.CURSEFORGE -> MiscSettings.hasShownCurseForgeIntroVideo.getValue()
        }
        if (!autoShowEnabled || alreadyShown) return

        when (platform) {
            Platform.MODRINTH -> MiscSettings.hasShownModrinthIntroVideo.save(true)
            Platform.CURSEFORGE -> MiscSettings.hasShownCurseForgeIntroVideo.save(true)
        }
        introPlatform = platform
    }

    SearchAddonScreen(
        mainScreenKey = mainScreenKey,
        parentScreenKey = downloadModScreenKey,
        parentCurrentKey = downloadScreenKey,
        screenKey = NormalNavKey.SearchMod,
        currentKey = downloadModScreenCurrentKey,
        platformClasses = PlatformClasses.MOD,
        initialPlatform = initialPlatform,
        onPlatformChange = { platform ->
            MiscSettings.searchModPlatform.save(platform)
            onPlatformChange(platform)
            maybeShowPlatformIntro(platform)
        },
        getCategories = { platform ->
            when (platform) {
                Platform.CURSEFORGE -> CurseForgeModCategory.entries
                Platform.MODRINTH -> ModrinthModCategory.entries
            }
        },
        enableModLoader = true,
        getModloaders = { platform ->
            when (platform) {
                Platform.CURSEFORGE -> curseForgeModLoaderFilters
                Platform.MODRINTH -> modrinthModLoaderFilters
            }
        },
        mapCategories = { platform, string ->
            when (platform) {
                Platform.MODRINTH -> {
                    ModrinthModCategory.entries.find { it.facetValue() == string }
                        ?: ModrinthFeatures.entries.find { it.facetValue() == string }
                }
                Platform.CURSEFORGE -> {
                    CurseForgeModCategory.entries.find { it.describe() == string }
                }
            }
        },
        swapToDownload = swapToDownload,
        installedInfo = installedInfo,
        onQuickDownload = onQuickDownload,
    )

    introPlatform?.let { platform ->
        AddonPlatformIntroVideoDialog(
            platform = platform,
            onDismiss = { introPlatform = null },
            onDisableFuturePlayback = {
                when (platform) {
                    Platform.MODRINTH -> MiscSettings.showModrinthIntroVideo.save(false)
                    Platform.CURSEFORGE -> MiscSettings.showCurseForgeIntroVideo.save(false)
                }
                introPlatform = null
            }
        )
    }
}
