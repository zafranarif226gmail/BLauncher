package com.movtery.zalithlauncher.game.download.wow

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class WowInstallerTest {
    private val hash = "a".repeat(128)
    private fun version(id: String, project: String = id, number: String = "1.0.0", deps: List<WowDependency> = emptyList(), loaders: List<String> = listOf("forge"), published: String = "2026-01-01") = WowVersion(
        id, project, number, listOf("1.20.1"), loaders,
        listOf(WowFile("$id.jar", "https://cdn.modrinth.com/data/$id.jar", 10, mapOf("sha512" to hash), true)), deps, published
    )
    private class Catalog(val list: Map<String, List<WowVersion>>) : WowCatalog {
        override suspend fun versions(project: String) = list[project].orEmpty()
        override suspend fun version(id: String) = list.values.flatten().first { it.id == id }
    }
    private inline fun rejects(block: () -> Unit) {
        try { block(); fail("Expected a safety rejection") } catch (expected: IllegalArgumentException) { }
        catch (expected: IllegalStateException) { }
    }
    @Test fun environmentGatesDoNotChangeGlobalAndroidSupport() {
        WowPolicy.requireEnvironment(30, true, "1.20.1", "47.4.2", 17, true)
        rejects { WowPolicy.requireEnvironment(29, true, "1.20.1", "47.4.2", 17, true) }
        rejects { WowPolicy.requireEnvironment(30, false, "1.20.1", "47.4.2", 17, true) }
        rejects { WowPolicy.requireEnvironment(30, true, "1.20.1", "47.4.1", 17, true) }
        rejects { WowPolicy.requireEnvironment(30, true, "1.21.1", "47.4.2", 17, true) }
        rejects { WowPolicy.requireEnvironment(30, true, "1.20.1", "47.4.2", 21, true) }
        rejects { WowPolicy.requireEnvironment(30, true, "1.20.1", "47.4.2", 17, false) }
    }
    @Test fun validatesExactRequestedRootsAndFileSafety() {
        assertTrue(WowPolicy.roots[0].accepts("1.20.1-6.0.8"))
        assertFalse(WowPolicy.roots[0].accepts("6.0.80"))
        assertTrue(WowPolicy.roots[1].accepts("2.4.13+hash"))
        assertFalse(WowPolicy.roots[1].accepts("2.4.10"))
        assertTrue(WowPolicy.roots[2].accepts("4.11.0"))
        assertFalse(WowPolicy.roots[2].accepts("4.11.01"))
        val file = version("good").file()
        rejects { WowPolicy.validateFile(file.copy(filename = "../evil.jar")) }
        rejects { WowPolicy.validateFile(file.copy(filename = "evil\\evil.jar")) }
        rejects { WowPolicy.validateFile(file.copy(url = "http://cdn.modrinth.com/x")) }
        rejects { WowPolicy.validateFile(file.copy(url = "https://cdn.modrinth.com.evil.test/x")) }
        rejects { WowPolicy.validateFile(file.copy(hashes = emptyMap())) }
        rejects { WowPolicy.validateFile(file.copy(size = -1)) }
    }
    @Test fun resolvesTransitiveDependenciesAndCyclesWithoutOptionalMods() = runBlocking {
        val a = version("a", deps = listOf(WowDependency("required", "b"), WowDependency("optional", "optional")))
        val b = version("b", deps = listOf(WowDependency("required", "a")))
        val plan = WowResolver(Catalog(mapOf("a" to listOf(a), "b" to listOf(b)))).resolve(listOf(WowRoot("a", "root") { true }))
        assertEquals(setOf("a", "b"), plan.versions.map { it.id }.toSet())
        assertEquals("a", plan.rootVersions["root"]?.id)
    }
    @Test fun refusesMissingVersionsConflictingPinsAndWrongLoader() = runBlocking {
        val create = version("create608", "create", "6.0.8")
        val old = version("create051", "create", "0.5.1")
        val clock = version("clock", deps = listOf(WowDependency("required", "create", "create051")))
        val catalog = Catalog(mapOf("create" to listOf(create, old), "clock" to listOf(clock)))
        rejects { WowResolver(catalog).resolve(listOf(WowRoot("create", "create") { it == "6.0.8" }, WowRoot("clock", "vs_clockwork") { true })) }
        rejects { WowResolver(catalog).resolve(listOf(WowRoot("create", "create") { it == "99" })) }
        rejects { WowResolver(Catalog(mapOf("x" to listOf(version("x", loaders = listOf("fabric")))))).resolve(listOf(WowRoot("x", "x") { true })) }
    }
    @Test fun refusesCatalogIncompatibilitiesAndMissingExternalDependencies() = runBlocking {
        val a = version("a", deps = listOf(WowDependency("incompatible", "b")))
        rejects { WowResolver(Catalog(mapOf("a" to listOf(a), "b" to listOf(version("b"))))).resolve(listOf(WowRoot("a", "a") { true }, WowRoot("b", "b") { true })) }
        rejects { WowResolver(Catalog(mapOf("a" to listOf(version("a", deps = listOf(WowDependency("required"))))))).resolve(listOf(WowRoot("a", "a") { true })) }
    }
    @Test fun forgeVersionRangesAreActuallyChecked() {
        assertTrue(WowPolicy.satisfies("47.4.2", "*"))
        assertTrue(WowPolicy.satisfies("6.0.8", "[6.0.7,)"))
        assertFalse(WowPolicy.satisfies("6.0.8", "[0.5.1,0.6)"))
        assertTrue(WowPolicy.satisfies("1.20.1", "1.20.1"))
        assertFalse(WowPolicy.satisfies("1.20.2", "1.20.1"))
        rejects { WowPolicy.satisfies("6.0.8", "\${create_version}") }
    }
    private fun jar(file: File, id: String = "create", number: String = "6.0.8", range: String = "[47.4.2,)") {
        ZipOutputStream(file.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("META-INF/mods.toml"))
            zip.write("""
                modLoader="javafml"
                loaderVersion="[47,)"
                [[mods]]
                modId="$id"
                version="$number"
                [[dependencies.$id]]
                modId="forge"
                mandatory=true
                versionRange="$range"
                side="BOTH"
                ["lithium:options"]
                mixin.ai.poi = false
            """.trimIndent().toByteArray())
            zip.closeEntry()
        }
    }
    private fun localVersion(file: File, id: String = "create"): WowVersion {
        val sha = MessageDigest.getInstance("SHA-512").digest(file.readBytes()).joinToString("") { "%02x".format(it) }
        return version(id).copy(files = listOf(WowFile(file.name, "https://cdn.modrinth.com/data/${file.name}", file.length(), mapOf("sha512" to sha), true)))
    }
    @Test fun stagedInstallIsVerifiedAtomicAndIdempotent() = runBlocking {
        val dir = Files.createTempDirectory("wow-install").toFile()
        try {
            val source = File(dir, "source.jar").also { jar(it) }
            val game = File(dir, "game").apply { mkdir(); File(this, "mods").mkdir() }
            val v = localVersion(source)
            val plan = WowPlan(listOf(v), mapOf("create" to v))
            val roots = listOf(WowRoot("create", "create") { it == "6.0.8" })
            var calls = 0
            WowTransaction.install(game, plan, roots, { _, target -> calls++; source.copyTo(target) })
            assertTrue(File(game, "mods/source.jar").isFile)
            assertTrue(File(game, "mods/.blauncher-wow.txt").isFile)
            assertFalse(game.listFiles()!!.any { it.name.startsWith(".blauncher-wow-") })
            WowTransaction.install(game, plan, roots, { _, _ -> fail("Idempotent install must not download") })
            assertEquals(1, calls)
        } finally { dir.deleteRecursively() }
    }
    @Test fun rejectedPlatformDoesNotActivateModsOrRemoveInstalledGame() = runBlocking {
        val dir = Files.createTempDirectory("wow-platform").toFile()
        try {
            val source = File(dir, "source.jar").also { jar(it) }
            val game = File(dir, "game").apply { mkdir() }
            val gameJson = File(game, "game.json").apply { writeText("installed Forge") }
            val v = localVersion(source)
            rejects {
                WowTransaction.install(game, WowPlan(listOf(v), mapOf("create" to v)),
                    listOf(WowRoot("create", "create") { true }),
                    download = { _, target -> source.copyTo(target) },
                    platformCheck = { error("Desktop-only native physics") })
            }
            assertFalse(File(game, "mods").exists())
            assertEquals("installed Forge", gameJson.readText())
        } finally { dir.deleteRecursively() }
    }

    @Test fun failedHashesCancellationOrRangesNeverCommit() = runBlocking {
        val dir = Files.createTempDirectory("wow-fail").toFile()
        try {
            val source = File(dir, "source.jar").also { jar(it, range = "[48,)") }
            val game = File(dir, "game").apply { mkdir() }
            val v = localVersion(source)
            val plan = WowPlan(listOf(v), mapOf("create" to v))
            val roots = listOf(WowRoot("create", "create") { true })
            rejects { WowTransaction.install(game, plan, roots, { _, target -> source.copyTo(target) }) }
            assertFalse(File(game, "mods").exists())
            rejects { WowTransaction.install(game, plan, roots, { _, target -> target.writeText("corrupt") }) }
            assertFalse(File(game, "mods").exists())
            try { WowTransaction.install(game, plan, roots, { _, _ -> throw CancellationException("cancel") }); fail("Expected cancellation") }
            catch (_: CancellationException) { }
            assertFalse(File(game, "mods").exists())
            assertFalse(game.listFiles()!!.any { it.name.startsWith(".blauncher-wow-") })
        } finally { dir.deleteRecursively() }
    }
    @Test fun preservesExistingModsAndDetectsFilesAddedDuringDownload() = runBlocking {
        val dir = Files.createTempDirectory("wow-existing").toFile()
        try {
            val source = File(dir, "source.jar").also { jar(it) }
            val game = File(dir, "game").apply { mkdir() }
            val mods = File(game, "mods").apply { mkdir() }
            val existing = File(mods, "my-mod.jar").apply { writeText("keep") }
            val v = localVersion(source)
            val plan = WowPlan(listOf(v), mapOf("create" to v))
            val roots = listOf(WowRoot("create", "create") { true })
            rejects { WowTransaction.install(game, plan, roots, { _, _ -> fail("Do not download into existing collection") }) }
            assertEquals("keep", existing.readText())
            existing.delete()
            rejects { WowTransaction.install(game, plan, roots, { _, target -> source.copyTo(target); existing.writeText("new") }) }
            assertEquals("new", existing.readText())
            assertFalse(File(mods, "source.jar").exists())
        } finally { dir.deleteRecursively() }
    }
}
