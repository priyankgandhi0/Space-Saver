package com.app.spacesaver.data

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class JunkScannerTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun file(path: File, name: String, size: Int): File =
        File(path, name).also { it.parentFile!!.mkdirs(); it.writeBytes(ByteArray(size) { 1 }) }

    private fun names(scan: JunkScan, kind: JunkKind) =
        scan.category(kind).entries.map { File(it.path).name }.sorted()

    @Test fun classifiesFiles() {
        val root = tmp.newFolder("root")
        file(root, "a.tmp", 10)
        file(root, "sub/b.LOG", 20)
        file(root, "app.apk", 30)
        file(root, "photo.jpg", 40)
        file(root, "empty.tmp", 0)
        val scan = JunkScanner(listOf(root), emptyList()).scan()
        assertEquals(listOf("a.tmp", "b.LOG"), names(scan, JunkKind.Temp))
        assertEquals(listOf("app.apk"), names(scan, JunkKind.Packages))
        assertEquals(30L, scan.category(JunkKind.Temp).bytes)
    }

    @Test fun ownCacheAndThumbnails() {
        val root = tmp.newFolder("root")
        val cache = tmp.newFolder("cache")
        file(cache, "x/y.bin", 100)
        file(root, "DCIM/.thumbnails/t.jpg", 5)
        val scan = JunkScanner(listOf(root), listOf(cache)).scan()
        assertEquals(listOf("x", ".thumbnails").sorted(), names(scan, JunkKind.Cache))
        assertEquals(105L, scan.category(JunkKind.Cache).bytes)
    }

    @Test fun emptyFoldersOnlyTopmostAndNotProtected() {
        val root = tmp.newFolder("root")
        File(root, "junk/deep/deeper").mkdirs()
        File(root, "DCIM").mkdirs()
        file(root, "keep/f.txt", 1)
        File(root, "Android/data/x").mkdirs()
        val scan = JunkScanner(listOf(root), emptyList()).scan()
        assertEquals(listOf("junk"), names(scan, JunkKind.EmptyFolders))
    }

    @Test fun findsTrashedFiles() {
        val root = tmp.newFolder("root")
        file(root, "Pictures/Screenshots/.trashed-1798-shot.png", 40)
        file(root, "Pictures/Screenshots/shot.png", 50)
        val scan = JunkScanner(listOf(root), emptyList()).scan()
        assertEquals(listOf(".trashed-1798-shot.png"), names(scan, JunkKind.Trashed))
        assertEquals(40L, scan.category(JunkKind.Trashed).bytes)
    }

    @Test fun chatMediaOnlyTheReDownloadableFolders() {
        val root = tmp.newFolder("root")
        val media = "Android/media/com.whatsapp/WhatsApp/Media"
        file(root, "$media/WhatsApp Animated Gifs/a.mp4", 12)
        file(root, "$media/WhatsApp Images/Sent/keep.jpg", 99)
        file(root, "$media/WhatsApp Documents/keep.pdf", 77)
        val scan = JunkScanner(listOf(root), emptyList()).scan()
        assertEquals(listOf("WhatsApp Animated Gifs"), names(scan, JunkKind.ChatMedia))
        // The user's own photos and documents are never listed anywhere.
        assertEquals(12L, scan.totalBytes)
    }

    @Test fun symlinksAreIgnored() {
        val root = tmp.newFolder("root")
        val outside = tmp.newFolder("outside")
        file(outside, "big.tmp", 50)
        val link = File(root, "link")
        val made = runCatching { Files.createSymbolicLink(link.toPath(), outside.toPath()) }.isSuccess
        if (!made) return
        val scan = JunkScanner(listOf(root), emptyList()).scan()
        assertTrue(scan.isEmpty)
    }

    @Test fun deleteCountsRealBytesAndRemovesFiles() {
        val root = tmp.newFolder("root")
        val a = file(root, "a.tmp", 10)
        val dir = File(root, "e").also { it.mkdirs() }
        val scanner = JunkScanner(listOf(root), emptyList())
        val result = scanner.delete(
            listOf(JunkEntry(a.path, 999, false), JunkEntry(dir.path, 0, true)),
        )
        assertEquals(10L, result.freedBytes)
        assertEquals(2, result.deleted)
        assertEquals(0, result.failed)
        assertFalse(a.exists())
        assertFalse(dir.exists())
    }

    @Test fun deleteRefusesPathsOutsideRoots() {
        val root = tmp.newFolder("root")
        val other = tmp.newFolder("other")
        val victim = file(other, "keep.txt", 7)
        val result = JunkScanner(listOf(root), emptyList())
            .delete(listOf(JunkEntry(victim.path, 7, false)))
        assertEquals(0L, result.freedBytes)
        assertEquals(1, result.failed)
        assertTrue(victim.exists())
    }

    @Test fun deleteRefusesTheRootItself() {
        val root = tmp.newFolder("root")
        file(root, "a.txt", 1)
        val result = JunkScanner(listOf(root), emptyList())
            .delete(listOf(JunkEntry(root.path, 1, true)))
        assertEquals(1, result.failed)
        assertTrue(root.exists())
    }
}
