package com.movtery.zalithlauncher.backup

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class BackupDirectoryTransactionTest {
    @get:Rule val temp = TemporaryFolder()
    private fun root(parent: File, name: String, text: String) = File(parent, name).apply { mkdirs(); File(this,"data").writeText(text) }
    @Test fun verifiedDirectoriesReplaceOnlyAfterPreparation() = runBlocking {
        val parent=temp.newFolder(); val target=root(parent,"files","old"); val stage=temp.newFolder(); root(stage,"app","new")
        val result=BackupDirectoryTransaction.apply(mapOf("app" to target),stage,File(stage,"journal.json"),
            commitRecords={ assertEquals("new", File(target,"data").readText()) },rollbackRecords={ fail("Unexpected rollback") })
        assertEquals(BackupDirectoryTransaction.Result.INSTALLED,result)
        assertEquals("new",File(target,"data").readText()); assertFalse(File(parent,".blauncher-old-app").exists())
    }
    @Test fun recordFailureRollsBackFilesAndDatabaseCallback() = runBlocking {
        val parent=temp.newFolder(); val target=root(parent,"files","old"); val stage=temp.newFolder(); root(stage,"app","new")
        var rolledBack=false
        try { BackupDirectoryTransaction.apply(mapOf("app" to target),stage,File(stage,"journal.json"),
            commitRecords={error("Simulated database error")},rollbackRecords={rolledBack=true}); fail("Should fail") }
        catch (_: IllegalStateException) { }
        assertTrue(rolledBack); assertEquals("old",File(target,"data").readText())
    }
    @Test fun crashDuringInstallRestoresPreviousRootAndRecords() = runBlocking {
        val parent=temp.newFolder(); val target=root(parent,"files","new"); root(parent,".blauncher-old-app","old")
        val stage=temp.newFolder(); val journal=File(stage,"journal.json").apply { writeText("{\"phase\":\"installing\",\"existed\":{\"app\":true}}") }
        var rolledBack=false
        assertEquals(BackupDirectoryTransaction.Result.ROLLED_BACK,BackupDirectoryTransaction.apply(mapOf("app" to target),stage,journal,
            commitRecords={fail("Must not recommit")},rollbackRecords={rolledBack=true}))
        assertTrue(rolledBack); assertEquals("old",File(target,"data").readText())
    }
    @Test fun crashAfterCommitCleansOldCopiesWithoutRollback() = runBlocking {
        val parent=temp.newFolder(); val target=root(parent,"files","new"); root(parent,".blauncher-old-app","old")
        val stage=temp.newFolder(); val journal=File(stage,"journal.json").apply { writeText("{\"phase\":\"committed\",\"existed\":{\"app\":true}}") }
        BackupDirectoryTransaction.apply(mapOf("app" to target),stage,journal,commitRecords={fail("Must not recommit")},rollbackRecords={fail("Must not rollback")})
        assertEquals("new",File(target,"data").readText()); assertFalse(File(parent,".blauncher-old-app").exists())
    }
}
