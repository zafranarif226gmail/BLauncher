package com.movtery.zalithlauncher.game.download.wow

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.nio.file.Files
import java.util.zip.ZipFile

/** Opt-in hosted artifact preparation. Does not execute mods, build their source or certify Android gameplay. */
class WowPreparationLiveTest {
    private val json = Json { ignoreUnknownKeys = true }
    private fun connection(url: String) = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 30000
        readTimeout = 90000
        instanceFollowRedirects = false
        setRequestProperty("User-Agent", "BLauncher-Wow-Preparation/1.0 (github.com/zafranarif226gmail/BLauncher)")
    }
    private fun text(url: String): String {
        val conn = connection(url)
        return try {
            check(conn.responseCode == 200) { "Catalog HTTP ${conn.responseCode}" }
            val bytes = conn.inputStream.use { it.readNBytes(8 * 1024 * 1024 + 1) }
            check(bytes.size <= 8 * 1024 * 1024) { "Catalog response too large" }
            bytes.toString(Charsets.UTF_8)
        } finally { conn.disconnect() }
    }
    private val catalog = object : WowCatalog {
        override suspend fun versions(project: String): List<WowVersion> = json.decodeFromString(text("https://api.modrinth.com/v2/project/${WowPolicy.safeId(project)}/version?game_versions=%5B%221.20.1%22%5D&loaders=%5B%22forge%22%5D&include_changelog=false"))
        override suspend fun version(id: String): WowVersion = json.decodeFromString(text("https://api.modrinth.com/v2/version/${WowPolicy.safeId(id)}"))
    }
    private fun download(spec: WowFile, target: File) {
        val conn = connection(spec.url)
        try {
            check(conn.responseCode == 200) { "CDN HTTP ${conn.responseCode}" }
            conn.inputStream.use { input -> target.outputStream().use { output ->
                val buffer = ByteArray(65536)
                var bytes = 0L
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    bytes += count
                    check(bytes <= spec.size) { "CDN response exceeds declared size" }
                    output.write(buffer, 0, count)
                }
            } }
        } finally { conn.disconnect() }
    }
    private fun report(name: String) = File("build/reports/$name").apply {
        parentFile.mkdirs()
        writeText("HOST ARTIFACT CHECK ONLY. No Android launch, physics, renderer or FPS certification.\n")
    }
    private fun describe(plan: WowPlan) = plan.versions.joinToString("\n") {
        "${it.projectId} ${it.id} ${it.number} ${it.file().filename} sha512=${it.file().hashes["sha512"]}"
    } + "\n"

    @Test fun createOnlyInstallsWithoutShipPhysicsAndUsesSupportedFlywheelOffBackend() = runBlocking {
        assumeTrue(System.getenv("BLAUNCHER_WOW_LIVE") == "1")
        val report = report("wow-create-install.txt")
        val dir = Files.createTempDirectory("wow-create-live").toFile()
        try {
            val plan = WowResolver(catalog).resolve(WowPreset.CREATE_ONLY.roots)
            report.appendText(describe(plan))
            val result = WowTransaction.install(dir, plan, WowPreset.CREATE_ONLY.roots,
                download = ::download,
                platformCheck = { files ->
                    WowNativeCompatibility.requireCompatible(files.map { it.second }, 183, false, File(dir, "wow-android-compatibility.txt"))
                    WowCreateCompatibility.prepare(dir)
                }
            )
            val files = plan.versions.map { File(dir, "mods/${it.file().filename}") }
            val versions = files.flatMap { WowJarValidator.inspect(it).versions.keys }.toSet()
            assertTrue("create" in versions)
            assertTrue(listOf("valkyrienskies", "vs_clockwork", "trackwork", "vs_eureka").none { it in versions })
            assertEquals("flywheel:off", org.tomlj.Toml.parse(File(dir, "config/flywheel-client.toml").toPath()).getString("backend"))
            // Verify the actual bundled Flywheel classes accept the root config key and register "off".
            val create = File(dir, "mods/${plan.rootVersions.getValue("create").file().filename}")
            ZipFile(create).use { zip ->
                val entry = zip.entries().asSequence().single { it.name.startsWith("META-INF/jarjar/") && it.name.contains("flywheel") && it.name.endsWith(".jar") }
                val flywheel = File(dir, "flywheel-inspection.jar")
                zip.getInputStream(entry).use { input -> flywheel.outputStream().use { input.copyTo(it) } }
                ZipFile(flywheel).use { nested ->
                    fun classText(name: String) = nested.getInputStream(nested.getEntry("dev/engine_room/flywheel/impl/$name.class")).use { String(it.readBytes(), Charsets.ISO_8859_1) }
                    assertTrue(classText("ForgeFlwConfig\$ClientConfig").contains("backend"))
                    assertTrue(classText("BackendManagerImpl").contains("off"))
                }
            }
            // Exercise the production idempotent retry, including its platform/config check.
            WowTransaction.install(dir, plan, WowPreset.CREATE_ONLY.roots, download = { _, _ -> error("Retry must not redownload") }, platformCheck = { filesOnRetry ->
                WowNativeCompatibility.requireCompatible(filesOnRetry.map { it.second }, 183, false, File(dir, "wow-android-compatibility.txt"))
                WowCreateCompatibility.prepare(dir)
            })
            report.appendText("PASS: Create-only host install and retry; no ship mods; actual bundled Flywheel config/backend classes checked.\n$result\n${File(dir, "wow-android-compatibility.txt").readText()}\nAndroid rendering and gameplay remain UNTESTED.\n")
        } catch (failure: Throwable) {
            report.appendText("FAILED: ${failure.message}\n")
            throw failure
        } finally { dir.deleteRecursively() }
    }

    @Test fun preparesClockworkTrackworkAndEurekaDependenciesWithoutActivatingPhysics() = runBlocking {
        assumeTrue(System.getenv("BLAUNCHER_WOW_LIVE") == "1")
        val report = report("wow-four-mod-preparation.txt")
        val dir = Files.createTempDirectory("wow-prepare-live").toFile()
        try {
            val roots = WowPolicy.preparationRoots
            val plan = WowResolver(catalog).resolve(roots)
            report.appendText(describe(plan))
            val files = plan.versions.map { version ->
                val spec = version.file()
                val file = File(dir, spec.filename)
                download(spec, file)
                assertEquals(spec.size, file.length())
                assertEquals(spec.hashes.getValue("sha512").lowercase(), WowTransaction.sha512(file))
                val meta = WowJarValidator.inspect(file)
                report.appendText("\n${file.name} provides ${meta.versions}\n" + meta.requirements.joinToString("\n") { "${it.owner} requires ${it.id} ${it.range}" } + "\n")
                version to file
            }
            WowJarValidator.validate(files, roots, plan.rootVersions)
            assertTrue(plan.rootVersions.keys.containsAll(listOf("create", "vs_clockwork", "trackwork", "vs_eureka")))
            val native = WowNativeCompatibility.inspect(files.map { it.second }, 183, true)
            assertFalse("Ship pack must remain blocked for the currently checked desktop payload", native.canActivate)
            assertFalse(File(dir, "mods").exists())
            report.appendText("\nPASS: All four requested mod artifacts downloaded, SHA-512 checked and Forge dependency ranges validated with their required libraries. Preparation ONLY; no mods directory committed.\n${native.text()}\nNo third-party source rebuild or Android gameplay test was performed.\n")
        } catch (failure: Throwable) {
            report.appendText("FAILED: ${failure.message}\n")
            throw failure
        } finally { dir.deleteRecursively() }
    }
}
