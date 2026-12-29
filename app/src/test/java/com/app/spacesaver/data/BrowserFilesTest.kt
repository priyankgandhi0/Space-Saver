package com.app.spacesaver.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

class BrowserFilesTest {
    private lateinit var root: File
    private val files = BrowserFiles(Dispatchers.Unconfined, mimeOf = { name -> if (name.endsWith(".png")) "image/png" else "" })

    @Before
    fun setUp() {
        root = Files.createTempDirectory("browser-test").toFile()
    }

    @After
    fun tearDown() {
        root.deleteRecursively()
    }

    private fun file(path: String, bytes: Int = 1, modified: Long = 0L): File =
        File(root, path).also {
            it.parentFile?.mkdirs()
            it.writeBytes(ByteArray(bytes))
            if (modified > 0) it.setLastModified(modified)
        }

    @Test
    fun foldersComeFirstThenFilesByName() = runBlocking {
        file("b.txt"); file("A.txt"); File(root, "zeta").mkdir(); File(root, "Alpha").mkdir()
        val names = files.list(root, BrowserSort.Name).map { it.name }
        assertEquals(listOf("Alpha", "zeta", "A.txt", "b.txt"), names)
    }

    @Test
    fun sortByDateIsNewestFirstAndBySizeIsLargestFirst() = runBlocking {
        file("old.bin", bytes = 5, modified = 1_000_000L)
        file("new.bin", bytes = 1, modified = 9_000_000L)
        assertEquals(listOf("new.bin", "old.bin"), files.list(root, BrowserSort.Date).map { it.name })
        assertEquals(listOf("old.bin", "new.bin"), files.list(root, BrowserSort.Size).map { it.name })
    }

    @Test
    fun hiddenNamesAreSkippedAndFolderCountsItsVisibleChildren() = runBlocking {
        file(".secret"); file("docs/a.txt"); file("docs/b.txt"); file("docs/.hidden")
        val entries = files.list(root, BrowserSort.Name)
        assertEquals(listOf("docs"), entries.map { it.name })
        assertEquals(2, entries.single().childCount)
        assertTrue(entries.single().isDirectory)
    }

    @Test
    fun fileEntryCarriesSizeAndMime() = runBlocking {
        file("pic.png", bytes = 42)
        val e = files.list(root, BrowserSort.Name).single()
        assertEquals(42L, e.sizeBytes)
        assertEquals("image/png", e.mimeType)
    }

    @Test
    fun searchFindsNamesInSubfoldersIgnoringCase() = runBlocking {
        file("one/Report_2024.pdf"); file("one/two/annual REPORT.txt"); file("notes.txt")
        val found = files.search(root, "report").map { it.name }
        assertEquals(listOf("annual REPORT.txt", "Report_2024.pdf"), found)
    }

    @Test
    fun searchSkipsHiddenAndTheTopLevelAndroidFolder() = runBlocking {
        file("Android/data/report.txt"); file(".trash/report.txt"); file("keep/report.txt")
        val found = files.search(root, "report", skipAndroidAt = root).map { it.path }
        assertEquals(listOf(File(root, "keep/report.txt").path), found)
    }

    @Test
    fun blankQueryFindsNothingAndLimitIsRespected() = runBlocking {
        repeat(5) { file("f$it.txt") }
        assertTrue(files.search(root, "   ").isEmpty())
        assertEquals(3, files.search(root, "f", limit = 3).size)
    }

    @Test
    fun categoryFindsFilesOfThatTypeEverywhereAndSkipsHiddenAndAndroid() = runBlocking {
        file("a.png"); file("deep/er/b.png"); file("notes.txt"); file("Android/data/c.png"); file(".cache/d.png")
        val found = files.byCategory(root, BrowserCategory.Photos, skipAndroidAt = root).map { it.name }.sorted()
        assertEquals(listOf("a.png", "b.png"), found)
    }

    @Test
    fun documentsAreMatchedByExtensionAndKeyParsing() = runBlocking {
        file("x.PDF"); file("y.docx"); file("z.png"); file("w.bin")
        val found = files.byCategory(root, BrowserCategory.Documents).map { it.name }.sorted()
        assertEquals(listOf("x.PDF", "y.docx"), found)
        assertEquals(BrowserCategory.Audio, BrowserCategory.fromKey("audio"))
        assertEquals(null, BrowserCategory.fromKey(""))
    }

    @Test
    fun apksAreMatchedByExtension() = runBlocking {
        file("app.apk"); file("sub/Other.APK"); file("app.apk.txt"); file("notes.txt")
        val found = files.byCategory(root, BrowserCategory.Apks).map { it.name }.sorted()
        assertEquals(listOf("Other.APK", "app.apk"), found)
    }

    @Test
    fun recentIsAnyFileChangedInTheLastWeek() = runBlocking {
        val day = 24L * 60 * 60 * 1000
        val now = 100 * day
        val clocked = BrowserFiles(Dispatchers.Unconfined, mimeOf = { "" }, now = { now })
        file("today.bin", modified = now - 1000)
        file("deep/six_days.txt", modified = now - 6 * day)
        file("old/eight_days.txt", modified = now - 8 * day)
        file(".hidden/new.txt", modified = now - 1000)
        val found = clocked.byCategory(root, BrowserCategory.Recent).map { it.name }.sorted()
        assertEquals(listOf("six_days.txt", "today.bin"), found)
    }

    @Test
    fun categoryLimitIsRespected() = runBlocking {
        repeat(5) { file("p$it.png") }
        assertEquals(2, files.byCategory(root, BrowserCategory.Photos, limit = 2).size)
    }

    @Test
    fun missingFolderListsNothing() = runBlocking {
        assertTrue(files.list(File(root, "nope"), BrowserSort.Name).isEmpty())
    }
}
