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

package com.movtery.zalithlauncher.game.launch

import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.channels.FileLock
import java.nio.channels.OverlappingFileLockException
import java.security.MessageDigest

/** Cross-process game session locks used to protect per-version options.txt writes. */
object GameSessionState {
    private const val LOCK_DIRECTORY = "game-session-locks"
    private val lock = Any()
    private val activeGameLocks = mutableMapOf<String, ActiveGameLock>()

    private data class ActiveGameLock(
        val file: RandomAccessFile,
        val fileLock: FileLock,
        var references: Int = 1
    )

    /** Holds a shared OS file lock for the whole game session. Shared locks allow two game sessions. */
    fun onGameStarted(gameDir: File, appFilesDir: File) {
        synchronized(lock) {
            val key = pathKey(gameDir)
            activeGameLocks[key]?.let { activeLock ->
                activeLock.references++
                return
            }

            val file = openLockFile(gameDir, appFilesDir)
            try {
                val fileLock = file.channel.lock(0L, Long.MAX_VALUE, true)
                activeGameLocks[key] = ActiveGameLock(file, fileLock)
            } catch (failure: Throwable) {
                runCatching { file.close() }
                throw failure
            }
        }
    }

    fun onGameStopped(gameDir: File) {
        synchronized(lock) {
            val key = pathKey(gameDir)
            val activeLock = activeGameLocks[key] ?: return
            activeLock.references--
            if (activeLock.references > 0) return

            activeGameLocks.remove(key)
            runCatching { activeLock.fileLock.release() }
            runCatching { activeLock.file.close() }
        }
    }

    /** Fails closed: lock errors are treated as an active game so options are never changed unsafely. */
    fun isGameRunning(gameDir: File, appFilesDir: File): Boolean = synchronized(lock) {
        val key = pathKey(gameDir)
        if (activeGameLocks.containsKey(key)) return@synchronized true

        val file = runCatching { openLockFile(gameDir, appFilesDir) }.getOrElse {
            return@synchronized true
        }
        try {
            val probe = try {
                file.channel.tryLock(0L, Long.MAX_VALUE, false)
            } catch (_: OverlappingFileLockException) {
                null
            } catch (_: Exception) {
                null
            }
            if (probe == null) {
                true
            } else {
                probe.release()
                false
            }
        } catch (_: Exception) {
            true
        } finally {
            runCatching { file.close() }
        }
    }

    /** Holds an exclusive OS file lock across the full options read/backup/write transaction. */
    fun <T> withGameStopped(gameDir: File, appFilesDir: File, action: () -> T): T = synchronized(lock) {
        val key = pathKey(gameDir)
        check(!activeGameLocks.containsKey(key)) {
            "Close this game before changing its options."
        }

        val file = openLockFile(gameDir, appFilesDir)
        val writeLock = try {
            file.channel.tryLock(0L, Long.MAX_VALUE, false)
        } catch (_: OverlappingFileLockException) {
            null
        } catch (failure: Exception) {
            runCatching { file.close() }
            throw IOException("Could not check whether this game is running.", failure)
        }
        if (writeLock == null) {
            runCatching { file.close() }
            error("Close this game before changing its options.")
        }

        try {
            action()
        } finally {
            runCatching { writeLock.release() }
            runCatching { file.close() }
        }
    }

    private fun openLockFile(gameDir: File, appFilesDir: File): RandomAccessFile {
        val lockFile = lockFile(gameDir, appFilesDir)
        val parent = lockFile.parentFile ?: throw IOException("The game session lock has no parent folder.")
        if (!parent.isDirectory && !parent.mkdirs() && !parent.isDirectory) {
            throw IOException("Could not create the game session lock folder.")
        }
        return RandomAccessFile(lockFile, "rw")
    }

    private fun lockFile(gameDir: File, appFilesDir: File): File {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(pathKey(gameDir).toByteArray(Charsets.UTF_8))
            .joinToString(separator = "") { byte -> "%02x".format(byte.toInt() and 0xff) }
        return File(File(appFilesDir, LOCK_DIRECTORY), "$digest.lock")
    }

    private fun pathKey(directory: File): String = runCatching {
        directory.canonicalPath
    }.getOrElse {
        directory.absolutePath
    }
}
