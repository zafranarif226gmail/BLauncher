package com.movtery.zalithlauncher.game.download.wow

import java.io.File
import java.util.zip.ZipFile

/** Conservative preflight, not an emulator/linker or proof that native JNI will execute. */
object WowNativeCompatibility {
    data class NativeFile(val path: String, val machine: Int?, val bits: Int?, val android: Boolean, val glibc: Boolean)
    data class Report(val targetMachine: Int, val files: List<NativeFile>, val blockers: List<String>) {
        val canActivate get() = blockers.isEmpty()
        fun text() = buildString {
            appendLine("BLauncher wow! native preflight — target ELF machine $targetMachine (64-bit)")
            appendLine("This is static inspection, NOT an Android gameplay/renderer/FPS certification.")
            files.forEach { appendLine("${it.path}: ELF=${it.machine}/${it.bits}, Android marker=${it.android}, desktop glibc=${it.glibc}") }
            blockers.forEach { appendLine("BLOCKED: $it") }
            if (canActivate) appendLine("No static native blocker found. Test a new world; on-device JNI execution remains unverified.")
            else appendLine("Mods were not activated. Do not rename desktop libraries or replace them with unrelated Android binaries; matching source/JNI Android ports are required.")
        }
    }

    fun inspect(jars: List<File>, targetMachine: Int, physicsRequired: Boolean): Report {
        require(targetMachine == 183 || targetMachine == 62) { "Only ARM64 and x86_64 Android processes are supported by wow!" }
        val found = mutableListOf<NativeFile>()
        val budget = longArrayOf(768L * 1024 * 1024, 128)
        fun scan(file: File, prefix: String, depth: Int) {
            check(depth <= 4 && --budget[1] >= 0) { "Native inspection archive limit exceeded" }
            ZipFile(file).use { zip ->
                val entries = zip.entries().asSequence().toList()
                check(entries.size <= 100000) { "Native inspection entry limit exceeded" }
                for (entry in entries.filter { !it.isDirectory }) {
                    val name = entry.name.lowercase()
                    if (name.endsWith(".jar")) {
                        check(entry.size in 0..budget[0]) { "Oversized nested archive in native inspection" }
                        val temp = File.createTempFile("wow-native-", ".jar", file.parentFile)
                        try {
                            zip.getInputStream(entry).use { input -> temp.outputStream().use { output ->
                                val buffer = ByteArray(65536)
                                while (true) {
                                    val count = input.read(buffer)
                                    if (count < 0) break
                                    budget[0] -= count
                                    check(budget[0] >= 0) { "Native inspection byte limit exceeded" }
                                    output.write(buffer, 0, count)
                                }
                            } }
                            scan(temp, "$prefix!/${entry.name}", depth + 1)
                        } finally { temp.delete() }
                    } else if (name.endsWith(".so") || name.contains(".so.") || name.endsWith(".dll") || name.endsWith(".dylib") || name.endsWith(".jnilib")) {
                        val header = ByteArray(64)
                        var headerSize = 0
                        var android = false
                        var glibc = false
                        var carry = ""
                        zip.getInputStream(entry).use { input ->
                            val buffer = ByteArray(65536)
                            while (true) {
                                val count = input.read(buffer)
                                if (count < 0) break
                                budget[0] -= count
                                check(budget[0] >= 0) { "Native inspection byte limit exceeded" }
                                if (headerSize < header.size) {
                                    val copy = minOf(count, header.size - headerSize)
                                    buffer.copyInto(header, headerSize, 0, copy)
                                    headerSize += copy
                                }
                                val text = carry + String(buffer, 0, count, Charsets.ISO_8859_1)
                                android = android || text.contains(".note.android.ident") || text.contains("/system/bin/linker64")
                                glibc = glibc || text.contains("libc.so.6") || text.contains("GLIBC_") || text.contains("ld-linux-")
                                carry = text.takeLast(64)
                            }
                        }
                        val elf = headerSize >= 20 && header[0] == 0x7f.toByte() && header[1] == 69.toByte() && header[2] == 76.toByte() && header[3] == 70.toByte()
                        val little = header[5] == 1.toByte()
                        val machine = if (!elf) null else if (little) (header[18].toInt() and 255) or ((header[19].toInt() and 255) shl 8) else ((header[18].toInt() and 255) shl 8) or (header[19].toInt() and 255)
                        val bits = if (!elf) null else if (header[4] == 2.toByte()) 64 else 32
                        found += NativeFile("$prefix!/${entry.name}", machine, bits, android, glibc)
                    }
                }
            }
        }
        jars.forEach { scan(it, it.name, 0) }
        val blockers = mutableListOf<String>()
        // Group platform variants by library basename. An Android alternative must be the same library.
        val families = found.groupBy { it.path.substringAfterLast('/').replace(Regex("\\.(so(?:\\..*)?|dll|dylib|jnilib)$"), "").removePrefix("lib") }
        for ((family, variants) in families) {
            if (variants.none { it.machine == targetMachine && it.bits == 64 && it.android && !it.glibc }) {
                blockers += "$family has no positively identified Android 64-bit binary for this CPU; desktop-only or unknown variants cannot be activated safely."
            }
        }
        if (physicsRequired && found.none { it.machine == targetMachine && it.bits == 64 && it.android && !it.glibc }) {
            blockers += "Android-native physics support for Valkyrien Skies/Clockwork could not be verified in this pack. A compatible upstream Android physics port is required; more RAM or Forge installation cannot replace it."
        }
        return Report(targetMachine, found, blockers)
    }

    fun requireCompatible(jars: List<File>, targetMachine: Int, physicsRequired: Boolean, reportFile: File) {
        val report = inspect(jars, targetMachine, physicsRequired)
        reportFile.writeText(report.text())
        check(report.canActivate) { "Minecraft/Forge is installed, but mod activation was stopped by the Android native compatibility check. ${report.blockers.first()} Details: ${reportFile.name}" }
    }
}
