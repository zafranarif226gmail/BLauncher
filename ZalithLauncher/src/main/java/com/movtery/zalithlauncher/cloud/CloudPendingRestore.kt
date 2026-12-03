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

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import android.os.Build
import android.os.Process
import java.io.File

/** Defers replacing MMKV settings until the next process start, before MMKV is initialized. */
internal object CloudPendingRestore {
    private const val PENDING_DIRECTORY = "cloud_restore_pending"
    private const val READY_FILE = "READY"
    private const val MMKV_DIRECTORY = "mmkv"
    private const val ROLLBACK_DIRECTORY = "mmkv_cloud_restore_previous"

    fun hasPendingRestore(context: Context): Boolean = readyFile(context).isFile

    fun begin(context: Context) {
        val pending = pendingDirectory(context)
        if (readyFile(context).isFile) {
            throw IllegalStateException("A previous cloud settings restore is waiting for the app to restart.")
        }
        pending.deleteRecursively()
        check(pending.mkdirs() || pending.isDirectory) { "Could not create temporary restore directory." }
    }

    fun stagedMmkvFile(context: Context, relativePath: String): File? {
        val clean = sanitize(relativePath) ?: return null
        if (!clean.startsWith("$MMKV_DIRECTORY/")) return null
        val root = File(pendingDirectory(context), MMKV_DIRECTORY).canonicalFile
        val target = File(root, clean.removePrefix("$MMKV_DIRECTORY/")).canonicalFile
        check(target.path.startsWith(root.path + File.separator)) { "Invalid staged settings path." }
        target.parentFile?.let { parent ->
            check(parent.mkdirs() || parent.isDirectory) { "Could not create temporary settings directory." }
        }
        return target
    }

    fun markReady(context: Context) {
        val stage = File(pendingDirectory(context), MMKV_DIRECTORY)
        check(stage.isDirectory && stage.walkTopDown().any { it.isFile }) {
            "Cloud settings restore staging area is empty."
        }
        readyFile(context).writeText("ready\n")
    }

    fun discard(context: Context) {
        pendingDirectory(context).deleteRecursively()
    }

    /** Must run before MMKV.initialize in ZLApplication. Failed swaps are retried next launch. */
    fun applyOnStartup(context: Context) {
        val processName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            Application.getProcessName()
        } else {
            val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            manager?.runningAppProcesses?.firstOrNull { it.pid == Process.myPid() }?.processName
        }
        if (processName != context.packageName || !hasPendingRestore(context)) return
        val pending = pendingDirectory(context)
        val staged = File(pending, MMKV_DIRECTORY)
        val target = File(context.filesDir, MMKV_DIRECTORY)
        val rollback = File(context.filesDir, ROLLBACK_DIRECTORY)

        if (staged.exists()) {
            if (rollback.exists() && target.exists()) rollback.deleteRecursively()
            if (target.exists() && !target.renameTo(rollback)) return
            if (!staged.renameTo(target)) {
                if (!target.exists() && rollback.exists()) rollback.renameTo(target)
                return
            }
        } else if (!target.isDirectory) {
            if (rollback.exists()) rollback.renameTo(target)
            return
        }

        if (target.isDirectory) {
            rollback.deleteRecursively()
            pending.deleteRecursively()
        }
    }

    private fun pendingDirectory(context: Context) = File(context.noBackupFilesDir, PENDING_DIRECTORY)
    private fun readyFile(context: Context) = File(pendingDirectory(context), READY_FILE)

    private fun sanitize(path: String): String? {
        if (path.startsWith('/') || path.contains('\\')) return null
        val segments = path.split('/')
        if (segments.isEmpty() || segments.any { it.isBlank() || it == "." || it == ".." }) return null
        return segments.joinToString("/")
    }
}
