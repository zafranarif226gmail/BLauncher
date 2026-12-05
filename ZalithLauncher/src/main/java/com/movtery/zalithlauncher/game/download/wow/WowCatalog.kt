package com.movtery.zalithlauncher.game.download.wow

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.apache.maven.artifact.versioning.DefaultArtifactVersion
import org.apache.maven.artifact.versioning.VersionRange
import java.net.URI

@Serializable
data class WowFile(val filename: String, val url: String, val size: Long, val hashes: Map<String, String>, val primary: Boolean = false)
@Serializable
data class WowDependency(
    @SerialName("dependency_type") val type: String,
    @SerialName("project_id") val projectId: String? = null,
    @SerialName("version_id") val versionId: String? = null
)
@Serializable
data class WowVersion(
    val id: String,
    @SerialName("project_id") val projectId: String,
    @SerialName("version_number") val number: String,
    @SerialName("game_versions") val gameVersions: List<String>,
    val loaders: List<String>, val files: List<WowFile>,
    val dependencies: List<WowDependency> = emptyList(),
    @SerialName("date_published") val published: String = ""
) {
    fun file(): WowFile = (files.singleOrNull { it.primary } ?: files.singleOrNull())
        ?.also { WowPolicy.validateFile(it) } ?: error("No unambiguous main JAR for $number")
}
data class WowRoot(val project: String, val modId: String, val accepts: (String) -> Boolean)
interface WowCatalog {
    suspend fun versions(project: String): List<WowVersion>
    suspend fun version(id: String): WowVersion
}

object WowPolicy {
    private fun hasVersion(number: String, expected: String) =
        Regex("(?<![0-9])${Regex.escape(expected)}(?![0-9])").containsMatchIn(number)
    val createRoots = listOf(WowRoot("create", "create") { hasVersion(it, "6.0.8") })
    // Preparation only: not used by either production install choice.
    val preparationRoots: List<WowRoot> get() = roots + listOf(
        WowRoot("trackwork", "trackwork") { true },
        WowRoot("EO8aSHxh", "vs_eureka") { true }
    )
    val roots = createRoots + listOf(
        WowRoot("valkyrien-skies", "valkyrienskies") {
            val version = Regex("(?<![0-9])2\\.[0-9]+\\.[0-9]+(?:[^0-9].*)?$").find(it)?.value
            version != null && DefaultArtifactVersion(version) >= DefaultArtifactVersion("2.4.11")
        },
        WowRoot("ordsPcFz", "kotlinforforge") { hasVersion(it, "4.11.0") },
        WowRoot("architectury-api", "architectury") { DefaultArtifactVersion(it) >= DefaultArtifactVersion("9.1.12") },
        WowRoot("84USeAvk", "vs_clockwork") { true }
    )

    fun requireDevice(sdk: Int, process64: Boolean) {
        require(sdk >= 30) { "wow! requires Android 11 or newer. Other launcher features still work on older supported Android versions." }
        require(process64) { "wow! requires a 64-bit BLauncher process." }
    }
    fun requireEnvironment(sdk: Int, process64: Boolean, minecraft: String?, forge: String?, java: Int, java64: Boolean) {
        requireDevice(sdk, process64)
        require(minecraft == "1.20.1" && forge == "47.4.2") { "Select Minecraft 1.20.1 with Forge 47.4.2 first. wow! does not replace your game or loader." }
        require(java == 17 && java64) { "Select an installed, compatible 64-bit Java 17 runtime in this version's settings first." }
    }
    fun compatible(v: WowVersion) = "1.20.1" in v.gameVersions && "forge" in v.loaders
    fun safeId(id: String): String = id.also { require(Regex("[A-Za-z0-9_-]{1,100}").matches(it)) { "Invalid catalog identifier" } }
    fun validateFile(file: WowFile) {
        require(Regex("[A-Za-z0-9][A-Za-z0-9._+() -]{0,199}\\.jar").matches(file.filename)) { "Unsafe mod filename" }
        val uri = URI(file.url)
        require(uri.scheme == "https" && uri.host == "cdn.modrinth.com" && uri.userInfo == null && uri.port == -1) { "Only official Modrinth CDN files are allowed" }
        require(file.size in 1..(256L * 1024 * 1024)) { "Invalid or oversized mod download" }
        require(file.hashes["sha512"]?.matches(Regex("[a-fA-F0-9]{128}")) == true) { "Missing SHA-512 integrity hash" }
    }
    fun satisfies(version: String, range: String): Boolean {
        require(!range.contains('$') && range.isNotBlank()) { "Unresolved Forge dependency version: $range" }
        if (range.trim() == "*") return true // Forge language-loader wildcard, used by bundled libraries.
        return if (range.startsWith('[') || range.startsWith('(')) {
            VersionRange.createFromVersionSpec(range).containsVersion(DefaultArtifactVersion(version))
        } else DefaultArtifactVersion(version) == DefaultArtifactVersion(range)
    }
}

data class WowPlan(val versions: List<WowVersion>, val rootVersions: Map<String, WowVersion>)

/** Conservative resolver: fail on conflicting pins; never silently replace a selected root. */
class WowResolver(private val catalog: WowCatalog) {
    suspend fun resolve(roots: List<WowRoot>): WowPlan {
        val rootVersions = linkedMapOf<String, WowVersion>()
        val selected = linkedMapOf<String, WowVersion>()
        val visited = mutableSetOf<String>()
        suspend fun choose(root: WowRoot): WowVersion {
            return catalog.versions(WowPolicy.safeId(root.project))
                .filter { WowPolicy.compatible(it) && root.accepts(it.number) }
                .maxByOrNull { it.published }
                ?: error("No matching Forge 1.20.1 release for ${root.modId}. No mods were changed.")
        }
        // Select roots first so recursive dependencies cannot silently change their versions.
        for (root in roots) {
            val v = choose(root)
            rootVersions[root.modId] = v
            val previous = selected.putIfAbsent(v.projectId, v)
            check(previous == null || previous.id == v.id) { "Conflicting root versions" }
        }
        suspend fun visit(v: WowVersion) {
            check(WowPolicy.compatible(v)) { "${v.number} is not marked for Forge 1.20.1" }
            if (!visited.add(v.id)) return
            check(visited.size <= 40) { "Too many required mod dependencies" }
            for (dep in v.dependencies.filter { it.type == "required" }) {
                val existing = dep.projectId?.let { selected[it] }
                if (existing != null) {
                    check(dep.versionId == null || dep.versionId == existing.id) { "${v.number} requires a different pinned dependency than ${existing.number}. No mods were changed." }
                    visit(existing)
                    continue
                }
                val next = dep.versionId?.let { catalog.version(WowPolicy.safeId(it)) }
                    ?: dep.projectId?.let { choose(WowRoot(it, it) { true }) }
                    ?: error("Required external dependency has no downloadable project/version. No mods were changed.")
                check(dep.projectId == null || next.projectId == dep.projectId) { "Catalog dependency project mismatch" }
                val previous = selected.putIfAbsent(next.projectId, next)
                check(previous == null || previous.id == next.id) { "Conflicting required dependency versions" }
                visit(next)
            }
        }
        selected.values.toList().forEach { visit(it) }
        for (v in selected.values) for (dep in v.dependencies.filter { it.type == "incompatible" }) {
            check(selected.values.none { (dep.projectId != null && it.projectId == dep.projectId && (dep.versionId == null || it.id == dep.versionId)) || (dep.projectId == null && dep.versionId == it.id) }) { "Catalog lists incompatible mods. No mods were changed." }
        }
        val result = selected.values.toList()
        val names = result.map { it.file().filename.lowercase() }
        check(names.distinct().size == names.size) { "Duplicate mod filenames" }
        check(result.sumOf { it.file().size } <= 512L * 1024 * 1024) { "Modpack download exceeds the 512 MiB safety limit" }
        return WowPlan(result, rootVersions)
    }
}
