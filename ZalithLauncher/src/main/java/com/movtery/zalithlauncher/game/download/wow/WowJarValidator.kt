package com.movtery.zalithlauncher.game.download.wow

import org.tomlj.Toml
import java.io.File
import java.io.InputStream
import java.io.ByteArrayOutputStream
import java.util.jar.Manifest
import java.util.zip.ZipFile

/** Read declared Forge ranges, including bundled jar-in-jar mods. Never executes mod code. */
object WowJarValidator {
    data class Requirement(val owner: String, val id: String, val range: String)
    data class Metadata(val versions: Map<String, String>, val requirements: List<Requirement>)
    private const val MAX_METADATA = 1024 * 1024

    private fun bounded(input: InputStream): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            check(output.size() + count <= MAX_METADATA) { "Oversized mod metadata" }
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }

    fun inspect(file: File, depth: Int = 0, budget: LongArray = longArrayOf(512L * 1024 * 1024, 64)): Metadata {
        check(depth <= 4 && --budget[1] >= 0) { "Too many bundled mod archives" }
        val versions = linkedMapOf<String, String>()
        val requirements = mutableListOf<Requirement>()
        fun add(meta: Metadata) {
            meta.versions.forEach { (id, version) ->
                val old = versions.putIfAbsent(id, version)
                check(old == null || old == version) { "Conflicting bundled mod versions for $id" }
            }
            requirements += meta.requirements
        }
        ZipFile(file).use { zip ->
            fun text(path: String): String? = zip.getEntry(path)?.let { entry ->
                zip.getInputStream(entry).use { input ->
                    val bytes = bounded(input)
                    check(bytes.size <= MAX_METADATA) { "Oversized mod metadata" }
                    bytes.toString(Charsets.UTF_8)
                }
            }
            val implementationVersion = zip.getEntry("META-INF/MANIFEST.MF")?.let { entry ->
                zip.getInputStream(entry).use { input ->
                    val bytes = bounded(input)
                    check(bytes.size <= MAX_METADATA) { "Oversized JAR manifest" }
                    Manifest(bytes.inputStream()).mainAttributes.getValue("Implementation-Version")
                }
            }
            text("META-INF/mods.toml")?.let { raw ->
                val toml = Toml.parse(raw)
                check(!toml.hasErrors()) { "Invalid Forge metadata in ${file.name}: ${toml.errors().firstOrNull()}" }
                fun resolve(version: String): String = version.replace("\${file.jarVersion}", implementationVersion.orEmpty()).also {
                    check(it.isNotBlank() && !it.contains('$')) { "Unresolved bundled mod version in ${file.name}" }
                }
                val mods = toml.getArray("mods")
                for (index in 0 until (mods?.size() ?: 0)) {
                    val mod = mods!!.getTable(index)
                    val id = mod.getString("modId") ?: error("Missing Forge mod ID")
                    val number = resolve(mod.getString("version") ?: error("Missing Forge mod version"))
                    add(Metadata(mapOf(id to number), emptyList()))
                    val deps = toml.getTable("dependencies")?.getArray(id)
                    for (dependencyIndex in 0 until (deps?.size() ?: 0)) {
                        val dep = deps!!.getTable(dependencyIndex)
                        if (dep.getBoolean("mandatory") == true && dep.getString("side") != "SERVER") {
                            requirements += Requirement(id, dep.getString("modId") ?: error("Missing dependency ID"), dep.getString("versionRange") ?: error("Missing dependency range"))
                        }
                    }
                }
                val loader = toml.getString("modLoader")
                if (loader == "javafml" || loader == "kotlinforforge") {
                    requirements += Requirement(file.name, if (loader == "javafml") "forge" else "kotlinforforge", toml.getString("loaderVersion") ?: error("Missing loader range"))
                } else check(loader == "lowcodefml") { "Unsupported Forge language loader: $loader" }
            }
            val nested = zip.entries().asSequence().filter { !it.isDirectory && it.name.startsWith("META-INF/jarjar/") && it.name.endsWith(".jar") }.toList()
            check(nested.size <= 40) { "Too many bundled libraries" }
            for (entry in nested) {
                check(entry.size in 0..budget[0]) { "Oversized bundled library" }
                val temp = File.createTempFile("wow-inspect-", ".jar", file.parentFile)
                try {
                    zip.getInputStream(entry).use { input ->
                        temp.outputStream().use { output ->
                            val buffer = ByteArray(8192)
                            while (true) {
                                val count = input.read(buffer)
                                if (count < 0) break
                                budget[0] -= count
                                check(budget[0] >= 0) { "Bundled libraries exceed safety limit" }
                                output.write(buffer, 0, count)
                            }
                        }
                    }
                    add(inspect(temp, depth + 1, budget))
                } finally { temp.delete() }
            }
        }
        return Metadata(versions, requirements)
    }

    fun validate(files: List<Pair<WowVersion, File>>, roots: List<WowRoot>, rootVersions: Map<String, WowVersion>) {
        val providers = linkedMapOf("minecraft" to "1.20.1", "forge" to "47.4.2", "java" to "17")
        val requirements = mutableListOf<Requirement>()
        for ((catalog, file) in files) {
            val metadata = inspect(file)
            for ((id, version) in metadata.versions) {
                val old = providers.putIfAbsent(id, version)
                check(old == null || old == version) { "Duplicate conflicting mod: $id" }
            }
            // Kotlin for Forge can be a language provider instead of a regular @Mod.
            if (catalog.id == rootVersions["kotlinforforge"]?.id && "kotlinforforge" !in metadata.versions) {
                providers["kotlinforforge"] = "4.11.0"
            }
            requirements += metadata.requirements
        }
        roots.forEach { root ->
            val version = providers[root.modId] ?: error("Downloaded pack does not provide ${root.modId}")
            check(root.accepts(version)) { "Downloaded ${root.modId} version $version does not match the requested preset" }
        }
        for (dep in requirements) {
            val version = providers[dep.id] ?: error("${dep.owner} requires missing ${dep.id} ${dep.range}. No mods were changed.")
            check(WowPolicy.satisfies(version, dep.range)) { "${dep.owner} needs ${dep.id} ${dep.range}, but selected $version. No mods were changed." }
        }
    }
}
