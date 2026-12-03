package com.movtery.zalithlauncher.utils.file

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.file.Files

class SafeDestinationTest {
    @get:Rule val temp = TemporaryFolder()
    @Test fun ordinaryNestedPathStaysInsideRoot() {
        val root = temp.newFolder()
        assertEquals(File(root, "mods/example.jar").canonicalFile, safeDestination(root, "mods/example.jar"))
    }
    @Test fun rejectsTraversalAndAbsoluteNames() {
        val root = temp.newFolder()
        for (name in listOf("../outside", "mods/../../outside", "/outside", "C:/outside", "..\\outside", ".", "")) {
            assertThrows(IllegalArgumentException::class.java) { safeDestination(root, name) }
        }
    }
    @Test fun extractionAllowsExplicitRootDirectoryEntries() = kotlinx.coroutines.runBlocking {
        val root = temp.newFolder()
        val archive = temp.newFile("root-entry.zip")
        java.util.zip.ZipOutputStream(archive.outputStream()).use { zip ->
            zip.putNextEntry(java.util.zip.ZipEntry("./")); zip.closeEntry()
            zip.putNextEntry(java.util.zip.ZipEntry("./mods/example.jar"))
            zip.write("sample".toByteArray()); zip.closeEntry()
        }
        java.util.zip.ZipFile(archive).use { it.extractFromZip("", root) }
        assertEquals("sample", File(root, "mods/example.jar").readText())
    }
    @Test fun rejectsExistingSymlinkEscapes() {
        val root = temp.newFolder()
        val outside = temp.newFolder()
        Files.createSymbolicLink(File(root, "mods").toPath(), outside.toPath())
        assertThrows(IllegalArgumentException::class.java) { safeDestination(root, "mods/example.jar") }
    }
}
