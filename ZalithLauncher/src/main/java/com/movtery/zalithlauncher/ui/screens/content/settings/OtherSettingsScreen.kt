package com.movtery.zalithlauncher.ui.screens.content.settings

import com.movtery.zalithlauncher.setting.BLauncherSettings
import com.movtery.zalithlauncher.setting.GameUiSettings

import android.os.BatteryManager
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.movtery.zalithlauncher.ui.components.DeveloperCredit
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.protection.DeviceProtection
import com.movtery.zalithlauncher.protection.ProtectionPolicy
import com.movtery.zalithlauncher.ui.base.BaseScreen
import com.movtery.zalithlauncher.ui.screens.NestedNavKey
import com.movtery.zalithlauncher.ui.screens.NormalNavKey
import com.movtery.zalithlauncher.ui.screens.TitledNavKey
import com.movtery.zalithlauncher.ui.screens.navigateTo
import com.movtery.zalithlauncher.ui.screens.content.settings.layouts.*
import com.movtery.zalithlauncher.viewmodel.ErrorViewModel
import com.movtery.zalithlauncher.viewmodel.LocalBackgroundViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

@Composable
fun OtherSettingsScreen(
    key: NestedNavKey.Settings,
    settingsScreenKey: TitledNavKey?,
    mainScreenKey: TitledNavKey?,
    submitError: (ErrorViewModel.ThrowableMessage) -> Unit
) {
    BaseScreen(
        Triple(key, mainScreenKey, false),
        Triple(NormalNavKey.Settings.Other, settingsScreenKey, false)
    ) { visible ->
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.settings_other), style = MaterialTheme.typography.headlineSmall)
            SwitchSettingsCard(unit = BLauncherSettings.startupIntro, title = stringResource(R.string.intro_startup), position = CardPosition.Top)
            SwitchSettingsCard(unit = BLauncherSettings.providerIntros, title = stringResource(R.string.intro_providers), position = CardPosition.Bottom)
            Text(stringResource(R.string.protection_title), style = MaterialTheme.typography.titleLarge)
            SwitchSettingsCard(unit = BLauncherSettings.phoneProtection, title = stringResource(R.string.protection_enabled), summary = stringResource(R.string.protection_summary), position = CardPosition.Top)
            IntSliderSettingsCard(unit = BLauncherSettings.storageReserveMb, title = stringResource(R.string.storage_reserve), valueRange = 256f..4096f, suffix = "MiB", position = CardPosition.Bottom, fineTuningControl = true)
            var status by remember { mutableStateOf(DeviceProtection.status()) }
            LaunchedEffect(visible) {
                if (visible) while (isActive) { status = DeviceProtection.status(); delay(5000) }
            }
            val unknown = stringResource(R.string.protection_unknown)
            status?.let { info ->
                val health = when (info.batteryHealth) {
                    BatteryManager.BATTERY_HEALTH_GOOD -> "Good (Android report)"
                    BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheating"
                    BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
                    BatteryManager.BATTERY_HEALTH_DEAD -> "Dead"
                    BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over-voltage"
                    BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> "Failure"
                    else -> unknown
                }
                Text("Battery: ${info.batteryPercent?.let { "$it%" } ?: unknown} · ${if (info.plugged) "Plugged in" else "Unplugged"}\nBattery temperature: ${info.temperatureC?.let { "$it°C" } ?: unknown}\nBattery health: $health\nAndroid thermal status: ${info.thermalStatus?.toString() ?: unknown}")
                ProtectionPolicy.workloadWarning(info.batteryPercent, info.plugged, info.temperatureC, info.thermalStatus)?.let {
                    Text(it, color = MaterialTheme.colorScheme.error)
                }
            }
            DeveloperCredit()
            SettingsCard(
                modifier = Modifier.fillMaxWidth(),
                position = CardPosition.Single,
                title = stringResource(R.string.settings_backup),
                summary = stringResource(R.string.settings_backup_summary),
                onClick = { key.backStack.navigateTo(NormalNavKey.Settings.Backup) }
            )
            Text(stringResource(R.string.fps_title), style = MaterialTheme.typography.titleLarge)
            SwitchSettingsCard(unit = BLauncherSettings.applyFpsLimit, title = stringResource(R.string.fps_apply), position = CardPosition.Top)
            IntSliderSettingsCard(unit = BLauncherSettings.gameFpsLimit, title = stringResource(R.string.fps_target), summary = stringResource(R.string.fps_explanation), valueRange = 1f..900f, suffix = "FPS", position = CardPosition.Bottom, fineTuningControl = true)
            SwitchSettingsCard(unit = BLauncherSettings.disableVsyncForFps, title = stringResource(R.string.fps_disable_vsync), position = CardPosition.Top)
            SwitchSettingsCard(
                checked = GameUiSettings.showFPS.state && GameUiSettings.showMenuBall.state,
                onCheckedChange = { enabled ->
                    GameUiSettings.showFPS.save(enabled)
                    if (enabled) GameUiSettings.showMenuBall.save(true)
                },
                title = stringResource(R.string.fps_measured_overlay),
                summary = stringResource(R.string.fps_measured_summary), position = CardPosition.Bottom
            )
            SwitchSettingsCard(
                unit = BLauncherSettings.heavyModpackProfile,
                title = stringResource(R.string.heavy_profile_title),
                summary = stringResource(R.string.heavy_profile_summary),
                position = CardPosition.Single
            )
            Text(stringResource(R.string.heavy_profile_warning), style = MaterialTheme.typography.bodyMedium)
            Text(stringResource(R.string.wallpaper_theme), style = MaterialTheme.typography.titleLarge)
            LocalBackgroundViewModel.current?.let { background ->
                CustomBackground(backgroundViewModel = background, submitError = submitError)
            }
            Text(stringResource(R.string.theme_colour), style = MaterialTheme.typography.titleLarge)
            ThemeColourPicker()
            CurseForgeAccessSettings()
        }
    }
}
