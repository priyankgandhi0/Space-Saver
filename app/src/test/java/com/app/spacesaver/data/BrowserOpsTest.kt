package com.app.spacesaver.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

class BrowserOpsTest {
    private lateinit var root: File
    private val ops = BrowserOps(Dispatchers.Unconfined)

    @Before
    fun setUp() {
        root = Files.createTempDirectory("ops-test").toFile().canonicalFile
    }

    @After
    fun tearDown() {
        root.deleteRecursively()
    }

    private fun file(path: String, text: String = "x"): File =
        File(root, path).also {
            it.parentFile?.mkdirs()
            it.writeText(text)
        }

    private fun dir(path: String): File = File(root, path).also { it.mkdirs() }

    @Test
    fun copyFileKeepsTheOriginal() = runBlocking {
        val src = file("a/one.txt", "hello")
        val dest = dir("b")
        assertEquals(OpSummary(1, 0), ops.copy(listOf(src), dest))
        assertEquals("hello", File(dest, "one.txt").readText())
        assertTrue(src.exists())
    }

    @Test
    fun copyIntoTheSameFolderMakesANumberedCopyAndNeverOverwrites() = runBlocking {
        val src = file("one.txt", "A")
        assertEquals(OpSummary(1, 0), ops.copy(listOf(src), root))
        assertEquals(OpSummary(1, 0), ops.copy(listOf(src), root))
        assertEquals("A", File(root, "one (1).txt").readText())
        assertEquals("A", File(root, "one (2).txt").readText())
        assertEquals("A", src.readText())
    }

    @Test
    fun copyFolderCopiesEverythingInside() = runBlocking {
        file("pics/x/1.jpg", "1"); file("pics/2.jpg", "2")
        val dest = dir("backup")
        assertEquals(OpSummary(1, 0), ops.copy(listOf(File(root, "pics")), dest))
        assertEquals("1", File(dest, "pics/x/1.jpg").readText())
        assertEquals("2", File(dest, "pics/2.jpg").readText())
    }

    @Test
    fun aFolderCannotBeCopiedOrMovedIntoItselfOrASubfolder() = runBlocking {
        val folder = dir("top")
        val sub = dir("top/sub")
        assertEquals(OpSummary(0, 1), ops.copy(listOf(folder), sub))
        assertEquals(OpSummary(0, 1), ops.move(listOf(folder), folder))
        assertTrue(folder.exists() && sub.exists())
        assertFalse(File(sub, "top").exists())
    }

    @Test
    fun moveRemovesTheOriginalAndRenamesOnAClash() = runBlocking {
        val src = file("a/one.txt", "moved")
        file("b/one.txt", "already here")
        assertEquals(OpSummary(1, 0), ops.move(listOf(src), File(root, "b")))
        assertFalse(src.exists())
        assertEquals("already here", File(root, "b/one.txt").readText())
        assertEquals("moved", File(root, "b/one (1).txt").readText())
    }

    @Test
    fun movingIntoTheFolderItIsAlreadyInChangesNothing() = runBlocking {
        val src = file("a/one.txt")
        assertEquals(OpSummary(1, 0), ops.move(listOf(src), File(root, "a")))
        assertTrue(src.exists())
        assertFalse(File(root, "a/one (1).txt").exists())
    }

    @Test
    fun missingSourceCountsAsFailed() = runBlocking {
        assertEquals(OpSummary(0, 1), ops.copy(listOf(File(root, "gone.txt")), root))
        assertEquals(OpSummary(0, 1), ops.move(listOf(File(root, "gone.txt")), root))
    }

    @Test
    fun deleteRemovesFilesAndWholeFolders() = runBlocking {
        val a = file("a.txt"); file("d/x/y.txt"); file("d/z.txt")
        assertEquals(OpSummary(2, 0), ops.delete(listOf(a, File(root, "d")), root))
        assertFalse(a.exists())
        assertFalse(File(root, "d").exists())
    }

    @Test
    fun deleteRefusesTheRootItselfAndAnythingOutsideIt() = runBlocking {
        val outside = Files.createTempDirectory("ops-outside").toFile().canonicalFile
        try {
            val keep = File(outside, "keep.txt").also { it.writeText("k") }
            val inside = file("in.txt")
            assertEquals(OpSummary(0, 1), ops.delete(listOf(root), root))
            assertEquals(OpSummary(0, 1), ops.delete(listOf(keep), root))
            assertTrue(root.exists() && inside.exists() && keep.exists())
        } finally {
            outside.deleteRecursively()
        }
    }

    @Test
    fun deletingASymlinkRemovesOnlyTheLinkNotItsTarget() = runBlocking {
        val target = dir("real"); file("real/precious.txt", "p")
        val link = File(root, "link")
        Files.createSymbolicLink(link.toPath(), target.toPath())
        assertEquals(OpSummary(1, 0), ops.delete(listOf(link), root))
        assertFalse(Files.exists(link.toPath(), java.nio.file.LinkOption.NOFOLLOW_LINKS))
        assertEquals("p", File(root, "real/precious.txt").readText())
    }

    @Test
    fun copyingAFolderSkipsSymlinksInsideIt() = runBlocking {
        val outside = Files.createTempDirectory("ops-outside").toFile().canonicalFile
        try {
            File(outside, "secret.txt").writeText("s")
            dir("src")
            file("src/ok.txt", "ok")
            Files.createSymbolicLink(File(root, "src/link").toPath(), outside.toPath())
            val dest = dir("dest")
            assertEquals(OpSummary(1, 0), ops.copy(listOf(File(root, "src")), dest))
            assertEquals("ok", File(dest, "src/ok.txt").readText())
            assertFalse(File(dest, "src/link").exists())
        } finally {
            outside.deleteRecursively()
        }
    }

    @Test
    fun renameWorksAndRefusesClashesAndBadNames() = runBlocking {
        val a = file("a.txt"); file("b.txt")
        assertEquals(NameResult.Ok, ops.rename(a, "c.txt"))
        assertTrue(File(root, "c.txt").exists())
        assertEquals(NameResult.Exists, ops.rename(File(root, "c.txt"), "b.txt"))
        for (bad in listOf("", "   ", ".", "..", "x/y")) {
            assertEquals("'$bad'", NameResult.Invalid, ops.rename(File(root, "c.txt"), bad))
        }
        assertEquals(NameResult.Ok, ops.rename(File(root, "c.txt"), "c.txt")) // same name: nothing to do
    }

    @Test
    fun newFolderChecksTheName() = runBlocking {
        assertEquals(NameResult.Ok, ops.createFolder(root, " Docs "))
        assertTrue(File(root, "Docs").isDirectory)
        assertEquals(NameResult.Exists, ops.createFolder(root, "Docs"))
        assertEquals(NameResult.Invalid, ops.createFolder(root, "a/b"))
    }

    @Test
    fun uniqueTargetPutsTheNumberBeforeTheExtension() {
        file("report.final.pdf"); dir("Folder")
        assertEquals("report.final (1).pdf", BrowserOps.uniqueTarget(root, "report.final.pdf").name)
        assertEquals("Folder (1)", BrowserOps.uniqueTarget(root, "Folder").name)
        assertEquals("fresh.txt", BrowserOps.uniqueTarget(root, "fresh.txt").name)
    }
}
