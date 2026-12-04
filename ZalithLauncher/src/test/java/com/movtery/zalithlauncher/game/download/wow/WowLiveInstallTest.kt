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
            report.appendText("\nPASS: $result\nNOT a phone gameplay/native-physics/FPS test.\n")
        } catch (failure: Throwable) {
            report.appendText("\nFAILED: ${failure.message}\nNo native gameplay support claim is made.\n")
            throw failure
        } finally { dir.deleteRecursively() }
    }
}
