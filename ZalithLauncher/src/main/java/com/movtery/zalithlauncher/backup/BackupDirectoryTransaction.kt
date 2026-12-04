package com.movtery.zalithlauncher.backup

import com.google.gson.Gson
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** Process-crash recovery journal. Original directories are retained until records commit. */
object BackupDirectoryTransaction {
    data class Journal(val phase: String, val existed: Map<String, Boolean>)
    enum class Result { INSTALLED, ROLLED_BACK, CLEANED }
    suspend fun apply(targets: Map<String, File>, staged: File, journalFile: File,
        commitRecords: suspend () -> Unit, rollbackRecords: suspend () -> Unit): Result {
        require(targets.keys.all { it.matches(Regex("[a-z_]+")) })
        val paths = targets.values.map { it.canonicalPath }
        require(paths.distinct().size == paths.size && paths.none { parent -> paths.any { it != parent && it.startsWith(parent + File.separator) } }) {
            "Overlapping restore destinations are not supported on this device"
        }
        val gson = Gson()
        fun old(alias: String) = File(targets.getValue(alias).parentFile, ".blauncher-old-$alias")
        fun prepared(alias: String) = File(targets.getValue(alias).parentFile, ".blauncher-new-$alias")
        fun cleanup() { targets.keys.forEach { check(old(it).deleteRecursively()); check(prepared(it).deleteRecursively()) } }
        fun write(journal: Journal) {
            val temp = File(journalFile.parentFile, "journal.tmp")
            temp.outputStream().use { stream -> stream.write(gson.toJson(journal).toByteArray()); stream.fd.sync() }
            Files.move(temp.toPath(), journalFile.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        }
        suspend fun rollback(existed: Map<String, Boolean>) {
            targets.forEach { (alias, target) ->
                if (old(alias).exists()) { check(target.deleteRecursively()); check(old(alias).renameTo(target)) }
                else if (existed[alias] == false) check(target.deleteRecursively())
                prepared(alias).deleteRecursively()
            }
            rollbackRecords()
        }
        if (journalFile.exists()) {
            val prior = gson.fromJson(journalFile.readText(), Journal::class.java)
            require(prior.existed.keys == targets.keys && prior.phase in listOf("committed", "installing")) { "Invalid restore journal" }
            if (prior.phase == "committed") { cleanup(); return Result.CLEANED }
            rollback(prior.existed)
            return Result.ROLLED_BACK
        }
        val existed = targets.mapValues { it.value.exists() }
        targets.forEach { (alias, target) ->
            check(!old(alias).exists()) { "Previous restore recovery data exists" }
            prepared(alias).deleteRecursively()
            val source = File(staged, alias)
            check(target.parentFile!!.usableSpace > source.walkTopDown().filter { it.isFile }.sumOf { it.length() } + 512L * 1024 * 1024) { "Not enough space to apply restore safely" }
            check(source.copyRecursively(prepared(alias))) { "Could not prepare restore files" }
            source.walkTopDown().filter { it.isFile && it.canExecute() }.forEach { file ->
                check(File(prepared(alias), file.relativeTo(source).path).setExecutable(true, true)) { "Could not preserve executable permission" }
            }
        }
        write(Journal("installing", existed))
        try {
            targets.forEach { (alias, target) ->
                if (target.exists()) check(target.renameTo(old(alias))) { "Could not preserve current data" }
                check(prepared(alias).renameTo(target)) { "Could not activate restored data" }
            }
            commitRecords()
            write(Journal("committed", existed))
        } catch (error: Throwable) {
            rollback(existed)
            journalFile.delete()
            throw IllegalStateException("Restore was rolled back; original data preserved", error)
        }
        cleanup()
        return Result.INSTALLED
    }
}
