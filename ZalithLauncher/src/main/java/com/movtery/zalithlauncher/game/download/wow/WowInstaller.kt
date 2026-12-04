package com.movtery.zalithlauncher.game.download.wow

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.Process
import com.movtery.zalithlauncher.game.addons.modloader.ModLoader
import com.movtery.zalithlauncher.game.multirt.RuntimesManager
import com.movtery.zalithlauncher.game.version.installed.Version
import com.movtery.zalithlauncher.protection.DeviceProtection
import com.movtery.zalithlauncher.setting.AllSettings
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

    suspend fun install(context: Context, version: Version, progress: suspend (String) -> Unit): String = withContext(Dispatchers.IO) {
        check(mutex.tryLock()) { "Another wow! installation is already running" }
        _busy.value = true
        try {
            val info = version.getVersionInfo()
            var runtimeName = version.getJavaRuntime().ifBlank { AllSettings.javaRuntime.getValue() }
            if (version.getJavaRuntime().isBlank() && AllSettings.autoPickJavaRuntime.getValue() && RuntimesManager.loadRuntime(runtimeName).javaVersion < 17) {
                runtimeName = RuntimesManager.getNearestJreName(17) ?: runtimeName
            }
            val runtime = RuntimesManager.forceReload(runtimeName)
            val java64 = runtime.isCompatible() && Architecture.archAsInt(runtime.arch) in listOf(Architecture.ARCH_ARM64, Architecture.ARCH_X86_64)
            WowPolicy.requireEnvironment(Build.VERSION.SDK_INT, Process.is64Bit(), info?.minecraftVersion, info?.getLoader(ModLoader.FORGE)?.version, runtime.javaVersion, java64)
            check(version.isIsolation()) { "Enable version isolation in this version's settings first. wow! will not change a shared game folder." }
            requireClosedGame(context)
            check(isNetworkAvailable(context)) { "wow! needs internet to download mods. Your existing offline launcher features still work." }
            progress("Finding the requested Forge releases and required dependencies…")
            val plan = WowResolver(OfficialWowCatalog()).resolve(WowPolicy.roots)
            DeviceProtection.requireSafeWrite(version.getGameDir(), plan.versions.sumOf { it.file().size } * 2)
            WowTransaction.install(
                gameDir = version.getGameDir(), plan = plan, roots = WowPolicy.roots,
                download = { spec, target ->
                    DeviceProtection.requireSafeWrite(target, spec.size)
                    downloadFile(spec.url, target, spec.hashes["sha1"])
                },
                beforeCommit = { requireClosedGame(context); DeviceProtection.requireSafeWorkload() },
                progress = progress
            )
        } finally {
            _busy.value = false
            mutex.unlock()
        }
    }
}
