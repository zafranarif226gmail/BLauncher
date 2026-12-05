package com.movtery.zalithlauncher.game.download.wow

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.Process
import com.movtery.zalithlauncher.protection.DeviceProtection
import com.movtery.zalithlauncher.utils.device.Architecture
import com.movtery.zalithlauncher.utils.network.downloadFile
import com.movtery.zalithlauncher.utils.network.httpGetJson
import com.movtery.zalithlauncher.utils.network.isNetworkAvailable
import io.ktor.http.Parameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import java.io.File

private class OfficialWowCatalog : WowCatalog {
    override suspend fun versions(project: String): List<WowVersion> = httpGetJson(
        "https://api.modrinth.com/v2/project/${WowPolicy.safeId(project)}/version",
        parameters = Parameters.build {
            append("game_versions", "[\"1.20.1\"]")
            append("loaders", "[\"forge\"]")
            append("include_changelog", "false")
        }
    )
    override suspend fun version(id: String): WowVersion = httpGetJson("https://api.modrinth.com/v2/version/${WowPolicy.safeId(id)}")
}

object WowInstaller {
    private val mutex = Mutex()
    private val _busy = MutableStateFlow(false)
    val busy = _busy.asStateFlow()

    private fun requireClosedGame(context: Context) {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        check(activityManager.runningAppProcesses.orEmpty().none { it.processName == "${context.packageName}:game" }) {
            "Close the running Minecraft game before using wow!"
        }
    }

    private fun requireDeviceNatives(context: Context, gameDir: File, files: List<Pair<WowVersion, File>>, preset: WowPreset) {
        val targetMachine = when (Architecture.getDeviceArchitecture()) {
            Architecture.ARCH_ARM64 -> 183
            Architecture.ARCH_X86_64 -> 62
            else -> error("Unsupported Android CPU for the wow! physics preset")
        }
        val report = File(gameDir, "wow-android-compatibility.txt")
        try {
            WowNativeCompatibility.requireCompatible(files.map { it.second }, targetMachine, physicsRequired = preset.physicsRequired, reportFile = report)
        } finally {
            if (report.isFile) {
                val memory = ActivityManager.MemoryInfo().also {
                    (context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(it)
                }
                report.appendText("\nLocal device: ${Build.MANUFACTURER} ${Build.MODEL}; Android ${Build.VERSION.RELEASE}; ABIs ${Build.SUPPORTED_ABIS.joinToString()}; RAM ${memory.totalMem / (1024 * 1024)} MiB.\n")
            }
        }
    }

    suspend fun install(context: Context, preset: WowPreset = WowPreset.FULL_PHYSICS, progress: suspend (String) -> Unit): String = withContext(Dispatchers.IO) {
        check(mutex.tryLock()) { "Another wow! installation is already running" }
        _busy.value = true
        try {
            WowPolicy.requireDevice(Build.VERSION.SDK_INT, Process.is64Bit())
            requireClosedGame(context)
            check(isNetworkAvailable(context)) { "wow! needs internet for Minecraft, Forge and mod downloads. Existing offline launcher features still work." }
            WowSetupSequence.run(
                installGame = { WowGameSetup.install(context, preset, progress) },
                installMods = { version ->
                    progress("Finding the requested Forge releases and required dependencies…")
                    val plan = WowResolver(OfficialWowCatalog()).resolve(preset.roots)
                    DeviceProtection.requireSafeWrite(version.getGameDir(), plan.versions.sumOf { it.file().size } * 2)
                    val result = WowTransaction.install(
                        gameDir = version.getGameDir(), plan = plan, roots = preset.roots,
                        download = { spec, target ->
                            DeviceProtection.requireSafeWrite(target, spec.size)
                            downloadFile(spec.url, target, spec.hashes["sha1"])
                        },
                        platformCheck = { files ->
                            requireDeviceNatives(context, version.getGameDir(), files, preset)
                            if (preset == WowPreset.CREATE_ONLY) {
                                requireClosedGame(context)
                                DeviceProtection.requireSafeWrite(version.getGameDir(), 4096)
                                WowCreateCompatibility.prepare(version.getGameDir())
                            }
                        },
                        beforeCommit = { requireClosedGame(context); DeviceProtection.requireSafeWorkload() },
                        progress = progress
                    )
                    if (preset == WowPreset.CREATE_ONLY) {
                        "Create-only setup complete in ${version.getGameDir().name}. Flywheel backend is off. Ships, Clockwork, Trackwork and Valkyrien Skies were NOT installed. Android rendering/gameplay still needs testing; use a new world."
                    } else result
                }
            )
        } finally {
            _busy.value = false
            mutex.unlock()
        }
    }
}
