package com.movtery.zalithlauncher.game.download.wow

import android.content.Context
import com.movtery.zalithlauncher.components.InstallableItem
import com.movtery.zalithlauncher.components.jre.Jre
import com.movtery.zalithlauncher.components.jre.UnpackJreTask
import com.movtery.zalithlauncher.coroutine.TaskFlowExecutor
import com.movtery.zalithlauncher.coroutine.TaskStage
import com.movtery.zalithlauncher.game.addons.modloader.ModLoader
import com.movtery.zalithlauncher.game.addons.modloader.forgelike.forge.ForgeVersions
import com.movtery.zalithlauncher.game.download.game.GameDownloadInfo
import com.movtery.zalithlauncher.game.download.game.GameInstaller
import com.movtery.zalithlauncher.game.multirt.RuntimesManager
import com.movtery.zalithlauncher.game.path.getGameHome
import com.movtery.zalithlauncher.game.path.getVersionsHome
import com.movtery.zalithlauncher.game.version.installed.SettingState
import com.movtery.zalithlauncher.game.version.installed.Version
import com.movtery.zalithlauncher.game.version.installed.VersionsManager
import com.movtery.zalithlauncher.keepalive.TaskKeepAlive
import com.movtery.zalithlauncher.protection.DeviceProtection
import com.movtery.zalithlauncher.ui.toAndroidString
import com.movtery.zalithlauncher.utils.device.Architecture
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import java.io.File
import java.nio.file.Files

/** Uses the launcher's real Minecraft downloader and Android Forge processor/JVM service. */
object WowGameSetup {
    private fun matches(version: Version?): Boolean = version?.let {
        it.isValid() && it.getVersionInfo()?.minecraftVersion == "1.20.1" &&
            it.getVersionInfo()?.getLoader(ModLoader.FORGE)?.version == "47.4.2" && it.isIsolation()
    } == true

    suspend fun install(context: Context, preset: WowPreset = WowPreset.FULL_PHYSICS, progress: suspend (String) -> Unit): Version = coroutineScope {
        progress("Preparing the bundled Android Java 17 runtime…")
        val unpack = UnpackJreTask(context, Jre.JRE_17)
        check(!unpack.isCheckFailed()) { "This APK does not contain Android Java 17 for this CPU. No desktop Java fallback is used." }
        if (unpack.checkState() != InstallableItem.State.FINISHED) {
            DeviceProtection.requireSafeWrite(File(getGameHome()), 512L * 1024 * 1024)
            unpack.run()
        }
        val runtime = RuntimesManager.forceReload(Jre.JRE_17.jreName)
        check(runtime.javaVersion == 17 && runtime.isCompatible() && Architecture.archAsInt(runtime.arch) in listOf(Architecture.ARCH_ARM64, Architecture.ARCH_X86_64)) {
            "Bundled Android Java 17 is not compatible with this 64-bit device."
        }
        val home = getGameHome()
        val reservation = WowInstanceStore.reserve(File(getVersionsHome(home)), preset) { directory ->
            matches(VersionsManager.loadVersion(home, directory.name))
        }
        val directory = reservation.directory
        if (!reservation.existing) {
            DeviceProtection.requireSafeWrite(directory, 2L * 1024 * 1024 * 1024)
            progress("Finding Minecraft 1.20.1 / Forge 47.4.2 installer…")
            val forge = ForgeVersions.fetchForgeList("1.20.1")?.firstOrNull {
                it.versionName == "47.4.2" && it.category == "installer" && it.inherit == "1.20.1"
            } ?: error("Official Forge 47.4.2 installer metadata is unavailable. Mods were not installed.")
            val work = Files.createTempDirectory(File(home).toPath(), ".blauncher-wow-game-").toFile()
            val installer = GameInstaller(context, GameDownloadInfo("1.20.1", directory.name, forge = forge), this, targetGameFolder = File(home), workDirectory = work)
            val executor = TaskFlowExecutor(this)
            var failed: Throwable? = null
            var completed = false
            val ticker = launch {
                while (true) {
                    val task = executor.tasksFlow.value.firstOrNull { it.task.stage.value == TaskStage.RUNNING }
                    if (task != null) {
                        val detail = task.task.message.value?.toAndroidString(context).orEmpty()
                        val percent = task.task.progress.value.takeIf { it >= 0 }?.let { " ${(it * 100).toInt()}%" }.orEmpty()
                        progress("${task.title.toAndroidString(context)}$percent\n$detail")
                    }
                    delay(500)
                }
            }
            TaskKeepAlive.acquire()
            try {
                executor.addPhases(installer.getTaskPhase(createIsolation = true))
                executor.executePhases(
                    onComplete = { completed = true },
                    onError = { failed = it },
                    onCancel = { failed = CancellationException("Minecraft/Forge setup cancelled; mods were not installed") }
                )
                currentCoroutineContext().ensureActive()
                failed?.let { throw it }
                check(completed) { "Minecraft/Forge setup did not finish; mods were not installed" }
            } finally {
                ticker.cancel()
                TaskKeepAlive.release()
                // Preserve any partial owned instance; never clear an existing target on cancellation.
                installer.cancelInstall(clearTarget = false)
                work.deleteRecursively()
            }
        }
        val version = VersionsManager.loadVersion(home, directory.name) ?: error("Installed Minecraft/Forge version could not be loaded")
        check(matches(version)) { "Minecraft/Forge installation verification failed; mods were not installed" }
        version.getVersionConfig().apply {
            isolationType = SettingState.ENABLE
            javaRuntime = runtime.name
            saveWithThrowable()
        }
        WowInstanceStore.markReady(directory, preset)
        VersionsManager.refresh("wow automatic game installation", trySetVersion = directory.name)
        progress("Minecraft 1.20.1 / Forge 47.4.2 is installed. Checking mods for this Android device…")
        version
    }
}
