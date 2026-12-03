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
    @Test fun rejectsExistingSymlinkEscapes() {
        val root = temp.newFolder()
        val outside = temp.newFolder()
        Files.createSymbolicLink(File(root, "mods").toPath(), outside.toPath())
        assertThrows(IllegalArgumentException::class.java) { safeDestination(root, "mods/example.jar") }
    }
}
