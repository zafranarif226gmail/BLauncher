package com.movtery.zalithlauncher.game.download.wow

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.decodeFromString
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.nio.file.Files

/** Hosted opt-in test: actual public metadata/JARs + production resolver/validator/commit.
 * A successful install does NOT execute Minecraft or certify Android native libraries. */
class WowLiveInstallTest {
    private fun connection(url: String): HttpURLConnection = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 30000
        readTimeout = 90000
        instanceFollowRedirects = false
        setRequestProperty("User-Agent", "BLauncher-Wow-Verification/1.0 (github.com/zafranarif226gmail/BLauncher)")
    }
    @Test fun verifiesOfficialForge4742Installer() {
        assumeTrue(System.getenv("BLAUNCHER_WOW_LIVE") == "1")
        val base = "https://maven.minecraftforge.net/net/minecraftforge/forge/1.20.1-47.4.2/forge-1.20.1-47.4.2-installer.jar"
        val file = File.createTempFile("wow-forge-", ".jar")
        try {
            val sumConnection = connection("$base.sha1")
            val expected = try {
                check(sumConnection.responseCode == 200)
                sumConnection.inputStream.bufferedReader().use { it.readText().trim().split(Regex("\\s+")).first() }
            } finally { sumConnection.disconnect() }
            check(expected.matches(Regex("[a-fA-F0-9]{40}")))
            val conn = connection(base)
            try {
                check(conn.responseCode == 200)
                conn.inputStream.use { input -> file.outputStream().use { output ->
                    val buffer = ByteArray(65536)
                    var bytes = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        bytes += count
                        check(bytes <= 64L * 1024 * 1024)
                        output.write(buffer, 0, count)
                    }
                } }
            } finally { conn.disconnect() }
            val actual = java.security.MessageDigest.getInstance("SHA-1").digest(file.readBytes()).joinToString("") { "%02x".format(it) }
            assertEquals(expected.lowercase(), actual)
            java.util.zip.ZipFile(file).use { zip ->
                val profile = zip.getInputStream(zip.getEntry("install_profile.json")).bufferedReader().use { it.readText() }
                assertTrue(profile.contains("1.20.1"))
                assertTrue(profile.contains("47.4.2"))
                assertNotNull(zip.getEntry("version.json"))
            }
            File("build/reports/wow-forge-installer.txt").apply { parentFile.mkdirs(); writeText("PASS: Official Minecraft 1.20.1 / Forge 47.4.2 installer downloaded and SHA-1 verified: $actual, ${file.length()} bytes. Profile and version JSON present. This does NOT execute Android Forge processors or launch Minecraft.\n") }
        } finally { file.delete() }
    }

    @Test fun installsRequestedMainStackFromOfficialMetadata() = runBlocking {
        assumeTrue("Live verification runs only when explicitly enabled", System.getenv("BLAUNCHER_WOW_LIVE") == "1")
        val json = Json { ignoreUnknownKeys = true }
        fun text(url: String): String {
            val conn = connection(url)
            return try {
                check(conn.responseCode == 200) { "Catalog HTTP ${conn.responseCode}" }
                conn.inputStream.bufferedReader().use { it.readText() }
            } finally { conn.disconnect() }
        }
        val catalog = object : WowCatalog {
            override suspend fun versions(project: String): List<WowVersion> = json.decodeFromString(text("https://api.modrinth.com/v2/project/${WowPolicy.safeId(project)}/version?game_versions=%5B%221.20.1%22%5D&loaders=%5B%22forge%22%5D&include_changelog=false"))
            override suspend fun version(id: String): WowVersion = json.decodeFromString(text("https://api.modrinth.com/v2/version/${WowPolicy.safeId(id)}"))
        }
        val report = File("build/reports/wow-live-install.txt").apply { parentFile.mkdirs() }
        val dir = Files.createTempDirectory("wow-live").toFile()
        try {
            val plan = WowResolver(catalog).resolve(WowPolicy.roots)
            report.writeText("Resolved public Forge 1.20.1 candidates:\n" + plan.versions.joinToString("\n") { "${it.projectId} ${it.id} ${it.number} ${it.file().filename}" } + "\n")
            val result = WowTransaction.install(dir, plan, WowPolicy.roots, download = { spec, target ->
                val conn = connection(spec.url)
                try {
                    check(conn.responseCode == 200) { "CDN HTTP ${conn.responseCode}" }
                    conn.inputStream.use { input -> target.outputStream().use { output ->
                        val buffer = ByteArray(65536)
                        var count = 0L
                        while (true) {
                            val n = input.read(buffer)
                            if (n < 0) break
                            count += n
                            check(count <= spec.size) { "CDN response exceeds declared size" }
                            output.write(buffer, 0, n)
                        }
                    } }
                } finally { conn.disconnect() }
                val metadata = WowJarValidator.inspect(target)
                report.appendText("\n${spec.filename} provides ${metadata.versions}\n" + metadata.requirements.joinToString("\n") { "${it.owner} requires ${it.id} ${it.range}" } + "\n")
            })
            assertTrue(File(dir, "mods/.blauncher-wow.txt").isFile)
            assertEquals(plan.versions.size, File(dir, "mods").listFiles()!!.count { it.extension == "jar" })
            val natives = WowNativeCompatibility.inspect(plan.versions.map { File(dir, "mods/${it.file().filename}") }, 183, physicsRequired = true)
            report.appendText("\nHOST FILE-INSTALL PASS: $result\n\nARM64 Android native preflight:\n${natives.text()}\n")
            assertFalse("Current desktop physics payload must not be silently labeled Android-supported", natives.canActivate)
            report.appendText("PASS: Android activation correctly blocked for this payload. NOT a phone gameplay/native-physics/FPS test.\n")
        } catch (failure: Throwable) {
            report.appendText("\nFAILED: ${failure.message}\nNo native gameplay support claim is made.\n")
            throw failure
        } finally { dir.deleteRecursively() }
    }
}
