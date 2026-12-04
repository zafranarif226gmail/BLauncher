package com.movtery.zalithlauncher.backup

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import android.os.Build
import android.os.Process
import androidx.room.withTransaction
import com.google.gson.Gson
import com.movtery.zalithlauncher.coroutine.TaskSystem
import com.movtery.zalithlauncher.database.AppDatabase
import com.movtery.zalithlauncher.game.account.Account
import com.movtery.zalithlauncher.game.account.auth_server.data.AuthServer
import com.movtery.zalithlauncher.game.path.GamePath
import com.movtery.zalithlauncher.game.path.GamePathManager
import com.tencent.mmkv.MMKV
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

object BackupManager {
    val busy = AtomicBoolean(false)
    private val gson = Gson()
    data class Records(val format: Int = 1, val accounts: List<Account>, val servers: List<AuthServer>,
        val paths: List<GamePath>, val roots: Map<String, String>)
    fun backupFolder(context: Context) = File(context.noBackupFilesDir, "completed-backups").apply { mkdirs() }
    fun latest(context: Context): File? = backupFolder(context).listFiles()?.filter { it.extension == "zip" }?.maxByOrNull { it.lastModified() }
    fun hasPendingRestore(context: Context) = File(pending(context), "READY").exists()
    fun canCancelRestore(context: Context) = !File(pending(context), "journal.json").exists()
    fun cancelPendingRestore(context: Context) {
        check(canCancelRestore(context)) { "An interrupted restore must be recovered before it can be cancelled" }
        check(pending(context).deleteRecursively())
    }
    private fun pending(context: Context) = File(context.noBackupFilesDir, "pending-backup-restore")

    private fun ensureIdle(context: Context) {
        check(TaskSystem.tasksFlow.value.isEmpty()) { "Wait for launcher downloads and other tasks to finish" }
        val processes = context.getSystemService(ActivityManager::class.java)?.runningAppProcesses.orEmpty()
        check(processes.none { it.processName == "${context.packageName}:game" || it.processName == "${context.packageName}:jvm" }) {
            "Close the running game/JVM before backup or restore"
        }
    }

    private suspend fun records(context: Context, roots: Map<String, String>): Records {
        val db = AppDatabase.getInstance(context)
        return db.withTransaction { Records(accounts = db.accountDao().getAllAccounts(), servers = db.authServerDao().getAllServers(),
            paths = db.gamePathDao().getAllPaths(), roots = roots) }
    }

    suspend fun create(context: Context, password: CharArray, progress: (Int) -> Unit): File = withContext(Dispatchers.IO) {
        check(busy.compareAndSet(false, true)) { "Another backup operation is running" }
        val work = File(context.cacheDir, "backup-snapshot-${UUID.randomUUID()}")
        try {
            ensureIdle(context)
            check(!pending(context).exists()) { "Finish or cancel the pending restore before creating a backup" }
            work.mkdirs()
            val base = linkedMapOf("app" to context.filesDir, "private" to context.getDir("files", 0), "runtimemod" to context.getDir("runtime_mod", 0),
                "external" to (context.getExternalFilesDir(null) ?: File(context.filesDir, "data_files")),
                "sharedprefs" to File(context.applicationInfo.dataDir, "shared_prefs"))
            val roots = linkedMapOf<String, File>()
            fun add(alias: String, file: File) {
                val canonical = file.canonicalFile
                if (!canonical.exists()) return
                if (roots.values.any { canonical == it || canonical.path.startsWith(it.path + File.separator) }) return
                require(roots.values.none { it.path.startsWith(canonical.path + File.separator) }) { "Overlapping game directories cannot be backed up safely" }
                roots[alias] = canonical
            }
            base.forEach { (alias, file) -> add(alias, file) }
            GamePathManager.waitForRefresh()
            GamePathManager.gamePathData.value.forEachIndexed { i, path ->
                val dir = File(path.path)
                if (!dir.exists() && path.id == GamePathManager.DEFAULT_ID) return@forEachIndexed
                require(dir.isDirectory && dir.canRead()) { "A configured game directory is unavailable; grant storage permission before a full backup" }
                add("game_${i.toString().padStart(3, '0')}", dir)
            }
            val snapshot = File(work, "records").apply { mkdirs() }
            File(snapshot, "launcher.json").writeText(gson.toJson(records(context, roots.mapValues { it.value.path })))
            val settings = File(work, "settings").apply { mkdirs() }
            check(MMKV.backupAllToDirectory(settings.path) > 0) { "Could not snapshot launcher settings" }
            val sources = roots.map { (alias, file) -> BackupArchive.Source(alias, file,
                if (alias == "app") setOf("mmkv") else emptySet()) } +
                listOf(BackupArchive.Source("records", snapshot), BackupArchive.Source("settings", settings))
            val output = File(backupFolder(context), "BLauncher-${System.currentTimeMillis()}.zip")
            BackupArchive.create(sources, output, password, progress)
            output
        } finally { password.fill('\u0000'); work.deleteRecursively(); busy.set(false) }
    }

    suspend fun stageRestore(context: Context, archive: File, password: CharArray, progress: (Int) -> Unit): BackupArchive.Manifest = withContext(Dispatchers.IO) {
        check(busy.compareAndSet(false, true)) { "Another backup operation is running" }
        val stage = pending(context)
        try {
            ensureIdle(context)
            if (stage.exists() && !File(stage, "READY").exists() && !File(stage, "journal.json").exists()) stage.deleteRecursively()
            check(!stage.exists()) { "A restore is already pending; reopen the launcher to finish it" }
            val manifest = BackupArchive.extractVerified(archive, password, stage, progress)
            val data = readRecords(File(stage, "records/launcher.json"))
            require(manifest.roots.toSet() == data.roots.keys + setOf("records", "settings")) { "Invalid backup root manifest" }
            require(data.roots.keys.all { it in setOf("app", "private", "runtimemod", "external", "sharedprefs") || it.matches(Regex("game_[0-9]{3}")) })
            require("app" in data.roots && File(stage, "settings").isDirectory)
            File(stage, "settings").copyRecursively(File(stage, "app/mmkv"), overwrite = false)
            File(stage, "restore-id").writeText(UUID.randomUUID().toString())
            File(stage, "READY").writeText("verified-v1")
            manifest
        } catch (error: Throwable) {
            // Do not delete an earlier pending restore if this operation never owned it.
            if (stage.exists() && !File(stage, "READY").exists()) stage.deleteRecursively()
            throw error
        } finally { password.fill('\u0000'); busy.set(false) }
    }

    private fun readRecords(file: File): Records {
        require(file.length() in 2..(32L * 1024 * 1024)) { "Missing or invalid launcher records" }
        val data = gson.fromJson(file.readText(), Records::class.java)
        require(data.format == 1 && data.accounts.size <= 10000 && data.servers.size <= 10000 && data.paths.size <= 100)
        require(data.accounts.map { it.uniqueUUID }.distinct().size == data.accounts.size)
        require(data.paths.map { it.id }.distinct().size == data.paths.size)
        return data
    }

    private suspend fun installRecords(context: Context, data: Records, remap: Map<String, File>?) {
        val db = AppDatabase.getInstance(context)
        db.withTransaction {
            db.accountDao().getAllAccounts().forEach { db.accountDao().deleteAccount(it) }
            db.authServerDao().getAllServers().forEach { db.authServerDao().deleteServer(it) }
            db.gamePathDao().getAllPaths().forEach { db.gamePathDao().deletePath(it) }
            data.accounts.forEach { db.accountDao().saveAccount(it) }
            data.servers.forEach { db.authServerDao().saveServer(it) }
            data.paths.forEach { path ->
                val mapped = if (remap == null) path.path else {
                    val original = File(path.path).canonicalPath
                    val match = data.roots.entries.sortedByDescending { it.value.length }.firstOrNull {
                        original == it.value || original.startsWith(it.value + File.separator)
                    } ?: error("Game path is not included in the backup")
                    val destination = remap[match.key] ?: error("Missing game restore root")
                    destination.path + original.removePrefix(match.value)
                }
                db.gamePathDao().savePath(path.copy(path = mapped))
            }
        }
    }

    /** Called before settings/Room consumers start, in the main process only. */
    suspend fun finishPendingRestore(context: Context) {
        val processName = if (Build.VERSION.SDK_INT >= 28) Application.getProcessName() else
            context.getSystemService(ActivityManager::class.java)?.runningAppProcesses?.find { it.pid == Process.myPid() }?.processName
        check(processName == "${context.packageName}:backup_restore") { "Restore requires the isolated recovery process" }
        // The original launcher can have open databases, settings, log files and native
        // components. Stop it before any filesystem swap, and wait for process death.
        val manager = context.getSystemService(ActivityManager::class.java)!!
        val consumers = setOf(context.packageName, "${context.packageName}:filemanager")
        manager.runningAppProcesses.orEmpty().filter { it.uid == android.os.Process.myUid() && it.processName in consumers }
            .forEach { Process.killProcess(it.pid) }
        var attempts = 0
        while (manager.runningAppProcesses.orEmpty().any { it.processName in consumers } && attempts++ < 50) {
            kotlinx.coroutines.delay(100)
        }
        check(manager.runningAppProcesses.orEmpty().none { it.processName in consumers }) { "Close all launcher windows before restoring" }
        val stage = pending(context)
        if (!File(stage, "READY").exists()) return
        ensureIdle(context)
        val data = readRecords(File(stage, "records/launcher.json"))
        val restoreId = File(stage, "restore-id").readText()
        require(restoreId.matches(Regex("[0-9a-f-]{36}"))) { "Invalid restore identifier" }
        val external = context.getExternalFilesDir(null) ?: File(context.filesDir, "data_files")
        val destinations = linkedMapOf("app" to context.filesDir, "private" to context.getDir("files", 0), "runtimemod" to context.getDir("runtime_mod", 0),
            "external" to external, "sharedprefs" to File(context.applicationInfo.dataDir, "shared_prefs"))
        data.roots.keys.filter { it.startsWith("game_") }.forEach { alias -> destinations[alias] = File(if ("external" in data.roots) external else context.filesDir, "recovered-games/$restoreId/$alias") }
        val journalFile = File(stage, "journal.json")
        val targets = data.roots.keys.filter { !it.startsWith("game_") }.associateWith { destinations.getValue(it) }.toMutableMap()
        // Custom paths are restored under app-owned external storage, never to arbitrary paths from a ZIP.
        data.roots.keys.filter { it.startsWith("game_") }.forEach { alias ->
            val container = File(stage, if ("external" in targets) "external" else "app")
            val recovered = File(container, "recovered-games/$restoreId/$alias")
            if (!journalFile.exists() && File(stage, alias).exists()) {
                check(!recovered.exists() && (recovered.parentFile!!.mkdirs() || recovered.parentFile!!.isDirectory))
                check(File(stage, alias).renameTo(recovered)) { "Could not prepare recovered game directory" }
            }
        }
        if (!journalFile.exists()) {
            val original = records(context, emptyMap())
            File(stage, "rollback-records.json").writeText(gson.toJson(original))
        }
        BackupDirectoryTransaction.apply(targets, stage, journalFile,
            commitRecords = { installRecords(context, data, destinations) },
            rollbackRecords = { installRecords(context, readRecords(File(stage, "rollback-records.json")), null) })
        AppDatabase.getInstance(context).close()
        check(stage.deleteRecursively()) { "Could not remove completed restore staging data" }
    }
}
