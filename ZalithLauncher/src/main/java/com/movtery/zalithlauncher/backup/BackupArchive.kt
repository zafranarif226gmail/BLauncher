package com.movtery.zalithlauncher.backup

import com.google.gson.Gson
import java.io.*
import java.nio.file.Files
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Portable encrypted ZIP. Every encrypted record is bounded to avoid GCM whole-file buffering. */
object BackupArchive {
    const val MAX_BYTES = 100L * 1024 * 1024 * 1024
    const val MAX_FILES = 200_000
    private const val CHUNK = 1024 * 1024
    private const val ITERATIONS = 210_000
    private val random = SecureRandom()
    private val gson = Gson()
    data class Header(val format: String = "blauncher-encrypted-v1", val iterations: Int = ITERATIONS, val salt: String)
    data class Item(val path: String, val entry: String, val size: Long, val sha256: String, val executable: Boolean = false)
    data class Manifest(val version: Int = 1, val createdAt: Long, val roots: List<String>, val files: List<Item>)
    data class Source(val root: String, val directory: File, val excluded: Set<String> = emptySet())

    fun safePath(name: String): Boolean = name.length in 1..2048 && !name.startsWith('/') &&
        '\\' !in name && ':' !in name && name.none { it.code < 32 } &&
        name.split('/').all { it.isNotEmpty() && it != "." && it != ".." }

    fun create(sources: List<Source>, output: File, password: CharArray, progress: (Int) -> Unit = {}): Manifest {
        require(password.size >= 12) { "Use a backup password with at least 12 characters" }
        require(sources.map { it.root }.distinct().size == sources.size)
        sources.forEach { require(it.root.matches(Regex("[a-z][a-z0-9_-]{0,63}"))) }
        val salt = ByteArray(16).also(random::nextBytes)
        val key = derive(password, salt)
        val items = mutableListOf<Item>()
        var total = 0L
        val temp = File(output.parentFile, output.name + ".incomplete")
        try {
            output.parentFile?.mkdirs()
            ZipOutputStream(temp.outputStream().buffered()).use { zip ->
                zip.setLevel(0)
                zip.putNextEntry(ZipEntry("backup.json"))
                zip.write(gson.toJson(Header(salt = Base64.getEncoder().encodeToString(salt))).toByteArray())
                zip.closeEntry()
                for (source in sources) {
                    val root = source.directory.canonicalFile
                    require(root.isDirectory) { "A backup source directory is unavailable" }
                    root.walkTopDown().onEnter { directory ->
                        require(!Files.isSymbolicLink(directory.toPath())) { "Symbolic links are not supported in backups" }
                        directory == root || directory.relativeTo(root).invariantSeparatorsPath !in source.excluded
                    }.onFail { _, error -> throw error }.forEach { file ->
                        val relative = file.relativeTo(root).invariantSeparatorsPath
                        if (relative.isEmpty() || relative in source.excluded || file.isDirectory) return@forEach
                        require(!Files.isSymbolicLink(file.toPath()) && file.isFile) { "Unsupported backup file" }
                        require(items.size < MAX_FILES && safePath(relative)) { "Too many files or invalid backup path" }
                        val beforeSize = file.length()
                        val modified = file.lastModified()
                        require(beforeSize <= MAX_BYTES - total) { "Backup exceeds the 100 GiB safety limit" }
                        val entry = "data/${items.size.toString().padStart(6, '0')}"
                        zip.putNextEntry(ZipEntry(entry))
                        val digest = MessageDigest.getInstance("SHA-256")
                        var size = 0L
                        file.inputStream().buffered().use { input ->
                            encrypt(input, zip, key, entry) { bytes, count ->
                                check(temp.parentFile!!.usableSpace > count + 512L * 1024 * 1024) { "Not enough free space to complete the backup safely" }
                                digest.update(bytes, 0, count); size += count
                                require(size <= beforeSize) { "A file changed during backup; retry with the game closed" }
                            }
                        }
                        zip.closeEntry()
                        require(file.length() == beforeSize && file.lastModified() == modified && size == beforeSize) {
                            "A file changed during backup; retry with the game closed"
                        }
                        total += size
                        items.add(Item("${source.root}/$relative", entry, size, digest.digest().hex(), file.canExecute()))
                        if (items.size % 50 == 0) progress(items.size)
                    }
                }
                val manifest = Manifest(createdAt = System.currentTimeMillis(), roots = sources.map { it.root }, files = items)
                zip.putNextEntry(ZipEntry("manifest.enc"))
                encrypt(ByteArrayInputStream(gson.toJson(manifest).toByteArray()), zip, key, "manifest.enc")
                zip.closeEntry()
            }
            require(!output.exists()) { "Choose a new backup filename" }
            val verified = ZipFile(temp).use { readManifest(it, password) }
            Files.move(temp.toPath(), output.toPath())
            progress(items.size)
            return verified
        } catch (error: Throwable) { temp.delete(); throw error }
        finally { key.fill(0) }
    }

    fun inspect(archive: File, password: CharArray): Manifest = ZipFile(archive).use { readManifest(it, password) }

    /** All content is verified in an empty staging directory; never writes into live launcher data. */
    fun extractVerified(archive: File, password: CharArray, staging: File, progress: (Int) -> Unit = {}): Manifest {
        require(!staging.exists()) { "Restore staging directory already exists" }
        require(staging.mkdirs()) { "Cannot create restore staging directory" }
        try {
            return ZipFile(archive).use { zip ->
                val manifest = readManifest(zip, password)
                val total = manifest.files.sumOf { it.size }
                require(staging.usableSpace > total + 512L * 1024 * 1024) { "Not enough free space to verify and stage this backup" }
                val header = header(zip)
                val key = derive(password, Base64.getDecoder().decode(header.salt))
                try {
                    manifest.roots.forEach { File(staging, it).mkdirs() }
                    manifest.files.forEachIndexed { index, item ->
                        val target = File(staging, item.path)
                        require(target.canonicalPath.startsWith(staging.canonicalPath + File.separator))
                        require(target.parentFile!!.mkdirs() || target.parentFile!!.isDirectory)
                        val digest = MessageDigest.getInstance("SHA-256")
                        var written = 0L
                        target.outputStream().buffered().use { output ->
                            zip.getInputStream(zip.getEntry(item.entry)).use { input ->
                                decrypt(input, output, key, item.entry, item.size) { bytes, count ->
                                    digest.update(bytes, 0, count); written += count
                                }
                            }
                        }
                        require(written == item.size && digest.digest().hex() == item.sha256) { "Backup checksum verification failed" }
                        if (item.executable) require(target.setExecutable(true, true)) { "Could not restore executable permission" }
                        if (index % 50 == 0 || index == manifest.files.lastIndex) progress(index + 1)
                    }
                    manifest
                } finally { key.fill(0) }
            }
        } catch (error: Throwable) { staging.deleteRecursively(); throw error }
    }

    private fun header(zip: ZipFile): Header {
        val entry = zip.getEntry("backup.json") ?: error("Not a BLauncher encrypted backup")
        require(entry.size in 1..4096) { "Invalid backup header" }
        val bytes = zip.getInputStream(entry).use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(4096)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                require(output.size() + n <= 4096) { "Backup header exceeds limit" }
                output.write(buffer, 0, n)
            }
            output.toByteArray()
        }
        val h = gson.fromJson(String(bytes, Charsets.UTF_8), Header::class.java)
        require(h.format == "blauncher-encrypted-v1" && h.iterations == ITERATIONS) { "Unsupported backup format" }
        require(Base64.getDecoder().decode(h.salt).size == 16) { "Invalid backup salt" }
        return h
    }

    private fun readManifest(zip: ZipFile, password: CharArray): Manifest {
        require(zip.size() in 2..MAX_FILES + 2) { "Too many ZIP entries" }
        val h = header(zip)
        val entries = zip.entries().asSequence().toList()
        require(entries.size <= MAX_FILES + 2 && entries.map { it.name }.distinct().size == entries.size) { "Invalid or duplicate ZIP entries" }
        val key = derive(password, Base64.getDecoder().decode(h.salt))
        val decoded = ByteArrayOutputStream()
        try {
            val entry = zip.getEntry("manifest.enc") ?: error("Missing encrypted manifest")
            zip.getInputStream(entry).use { decrypt(it, decoded, key, "manifest.enc", 64L * 1024 * 1024) }
        } finally { key.fill(0) }
        val m = gson.fromJson(decoded.toString("UTF-8"), Manifest::class.java)
        require(m.version == 1 && m.roots.isNotEmpty() && m.roots.size <= 256 && m.roots.distinct().size == m.roots.size)
        require(m.roots.all { it.matches(Regex("[a-z][a-z0-9_-]{0,63}")) })
        require(m.files.size <= MAX_FILES && m.files.map { it.path }.distinct().size == m.files.size)
        var total = 0L
        m.files.forEachIndexed { index, item ->
            require(safePath(item.path) && item.path.substringBefore('/') in m.roots && '/' in item.path)
            require(item.entry == "data/${index.toString().padStart(6, '0')}" && zip.getEntry(item.entry) != null)
            require(item.size >= 0 && item.size <= MAX_BYTES - total && item.sha256.matches(Regex("[0-9a-f]{64}")))
            total += item.size
        }
        require(entries.map { it.name }.toSet() == (m.files.map { it.entry } + listOf("backup.json", "manifest.enc")).toSet()) { "Unexpected ZIP entry" }
        return m
    }

    private fun derive(password: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password, salt, ITERATIONS, 256)
        return try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded }
        finally { spec.clearPassword() }
    }

    private fun cipher(mode: Int, key: ByteArray, iv: ByteArray, entry: String, index: Int, length: Int): Cipher =
        Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
            updateAAD("BLauncher/v1/$entry/$index/$length".toByteArray(Charsets.UTF_8))
        }

    private fun encrypt(input: InputStream, output: OutputStream, key: ByteArray, entry: String, observed: (ByteArray, Int) -> Unit = { _, _ -> }) {
        val data = DataOutputStream(output)
        val buffer = ByteArray(CHUNK)
        var index = 0
        while (true) {
            val size = input.read(buffer)
            if (size < 0) break
            if (size == 0) continue
            observed(buffer, size)
            val iv = ByteArray(12).also(random::nextBytes)
            data.writeInt(size); data.write(iv)
            data.write(cipher(Cipher.ENCRYPT_MODE, key, iv, entry, index++, size).doFinal(buffer, 0, size))
        }
        val iv = ByteArray(12).also(random::nextBytes)
        data.writeInt(0); data.write(iv)
        data.write(cipher(Cipher.ENCRYPT_MODE, key, iv, entry, index, 0).doFinal())
    }

    private fun decrypt(input: InputStream, output: OutputStream, key: ByteArray, entry: String, maxBytes: Long, observed: (ByteArray, Int) -> Unit = { _, _ -> }) {
        val data = DataInputStream(input)
        var total = 0L
        var index = 0
        while (true) {
            val size = data.readInt()
            require(size in 0..CHUNK && size.toLong() <= maxBytes - total) { "Invalid encrypted chunk length" }
            val iv = ByteArray(12).also(data::readFully)
            val encrypted = ByteArray(size + 16).also(data::readFully)
            val plain = cipher(Cipher.DECRYPT_MODE, key, iv, entry, index++, size).doFinal(encrypted)
            if (size == 0) { require(data.read() == -1) { "Trailing encrypted data" }; break }
            output.write(plain); observed(plain, plain.size); total += plain.size
        }
    }

    fun sha256(file: File): String = MessageDigest.getInstance("SHA-256").run {
        file.inputStream().use { input -> val b = ByteArray(CHUNK); while (true) { val n = input.read(b); if (n < 0) break; update(b, 0, n) } }
        digest().hex()
    }
    private fun ByteArray.hex(): String = joinToString("") { "%02x".format(it.toInt() and 255) }
}
