package com.app.spacesaver.data

import java.io.File
import java.nio.file.Files

/** What kind of junk an entry is. Order here is the order shown on screen. */
enum class JunkKind { Cache, Temp, Packages, Trashed, ChatMedia, EmptyFolders }

/** One file or folder the scan found. [bytes] is 0 for an empty folder. */
data class JunkEntry(val path: String, val bytes: Long, val isDirectory: Boolean)

data class JunkCategory(val kind: JunkKind, val entries: List<JunkEntry>) {
    val bytes: Long get() = entries.sumOf { it.bytes }
    val count: Int get() = entries.size
}

data class JunkScan(val categories: List<JunkCategory>) {
    val totalBytes: Long get() = categories.sumOf { it.bytes }
    val isEmpty: Boolean get() = categories.all { it.entries.isEmpty() }
    fun category(kind: JunkKind): JunkCategory = categories.first { it.kind == kind }
}

/** Outcome of a clean-up. [freedBytes] counts only bytes of files that were really deleted. */
data class JunkDeleteResult(val freedBytes: Long, val deleted: Int, val failed: Int)

/**
 * Finds junk and deletes it. Plain `java.io.File`, so it is unit tested on a temporary folder.
 *
 * What counts as junk (kept narrow on purpose, nothing here is a user's own document or photo):
 * - [JunkKind.Cache]: everything in this app's own cache folders, and `.thumbnails` folders.
 * - [JunkKind.Temp]: files ending in .tmp, .temp, .log, .crdownload, .part or .partial.
 * - [JunkKind.Packages]: .apk installer files.
 * - [JunkKind.Trashed]: `.trashed-*` files, photos and videos in Android's own Trash. Deleting them for good
 *   means Undo can no longer bring them back.
 * - [JunkKind.ChatMedia]: WhatsApp's animated GIF, sticker and profile photo folders (re-downloadable).
 *   Never the user's sent or received photos, videos, voice notes or documents.
 * - [JunkKind.EmptyFolders]: folders that hold no file at all (only the topmost one is listed).
 *
 * Never looked at: the top-level `Android` folder (other apps' data, Android blocks it anyway), symbolic
 * links, and the standard folders (DCIM, Download, ...) themselves even when empty.
 * Other apps' cache folders are not touched: Android does not let a normal app clear them.
 */
class JunkScanner(
    /** Shared storage roots to walk (needs All files access). Empty means only the own cache is scanned. */
    private val roots: List<File>,
    /** This app's own cache folders. Always allowed. */
    private val ownCacheDirs: List<File>,
) {
    private class Acc(val onProgress: (checked: Int, foundBytes: Long) -> Unit) {
        val cache = ArrayList<JunkEntry>()
        val temp = ArrayList<JunkEntry>()
        val packages = ArrayList<JunkEntry>()
        val trashed = ArrayList<JunkEntry>()
        val chat = ArrayList<JunkEntry>()
        val empty = ArrayList<JunkEntry>()
        var checked = 0
        var found = 0L

        fun tick() {
            checked++
            if (checked % PROGRESS_EVERY == 0) onProgress(checked, found)
        }

        fun add(list: MutableList<JunkEntry>, entry: JunkEntry) {
            list += entry
            found += entry.bytes
        }
    }

    fun scan(
        isCancelled: () -> Boolean = { false },
        onProgress: (checked: Int, foundBytes: Long) -> Unit = { _, _ -> },
    ): JunkScan {
        val acc = Acc(onProgress)
        for (dir in ownCacheDirs) {
            dir.listFiles()?.forEach { child ->
                if (isCancelled() || isSymlink(child)) return@forEach
                acc.tick()
                val bytes = sizeOf(child)
                if (bytes > 0 || child.isDirectory) acc.add(acc.cache, JunkEntry(child.path, bytes, child.isDirectory))
            }
        }
        for (root in roots) {
            if (isCancelled()) break
            walk(root, isRoot = true, acc, isCancelled)
            scanChatMedia(root, acc, isCancelled)
        }
        onProgress(acc.checked, acc.found)
        return JunkScan(
            listOf(
                JunkCategory(JunkKind.Cache, acc.cache),
                JunkCategory(JunkKind.Temp, acc.temp),
                JunkCategory(JunkKind.Packages, acc.packages),
                JunkCategory(JunkKind.Trashed, acc.trashed),
                JunkCategory(JunkKind.ChatMedia, acc.chat),
                JunkCategory(JunkKind.EmptyFolders, acc.empty),
            ),
        )
    }

    /** Adds the re-downloadable WhatsApp folders. They live under `Android/media`, which [walk] skips. */
    private fun scanChatMedia(root: File, acc: Acc, isCancelled: () -> Boolean) {
        for (base in CHAT_BASES) {
            val mediaDir = File(root, base)
            if (!mediaDir.isDirectory || isSymlink(mediaDir)) continue
            for (sub in CHAT_FOLDERS) {
                if (isCancelled()) return
                val dir = File(mediaDir, sub)
                if (!dir.isDirectory || isSymlink(dir)) continue
                acc.tick()
                val bytes = sizeOf(dir)
                if (bytes > 0) acc.add(acc.chat, JunkEntry(dir.path, bytes, true))
            }
        }
    }

    /** Returns true when [dir] holds no file anywhere below it. Unreadable folders count as not empty. */
    private fun walk(dir: File, isRoot: Boolean, acc: Acc, isCancelled: () -> Boolean): Boolean {
        val children = dir.listFiles() ?: return false
        var hasContent = false
        val emptyDirs = ArrayList<File>()
        for (child in children) {
            if (isCancelled()) return false
            acc.tick()
            if (isSymlink(child)) {
                hasContent = true
            } else if (child.isDirectory) {
                when {
                    isRoot && child.name == "Android" -> hasContent = true
                    child.name == ".thumbnails" -> {
                        acc.add(acc.cache, JunkEntry(child.path, sizeOf(child), true))
                        hasContent = true
                    }
                    walk(child, isRoot = false, acc, isCancelled) -> emptyDirs += child
                    else -> hasContent = true
                }
            } else {
                hasContent = true
                val bytes = child.length()
                if (bytes > 0) {
                    if (child.name.startsWith(TRASH_PREFIX)) {
                        acc.add(acc.trashed, JunkEntry(child.path, bytes, false))
                    } else {
                        when (child.name.substringAfterLast('.', "").lowercase()) {
                            "apk" -> acc.add(acc.packages, JunkEntry(child.path, bytes, false))
                            in TEMP_EXTENSIONS -> acc.add(acc.temp, JunkEntry(child.path, bytes, false))
                        }
                    }
                }
            }
        }
        // A folder with no file below it is reported by its parent, so only the topmost one is listed.
        if (!hasContent && !isRoot) return true
        for (e in emptyDirs) {
            if (!(isRoot && e.name in PROTECTED_TOP_LEVEL)) acc.add(acc.empty, JunkEntry(e.path, 0, true))
        }
        return false
    }

    /**
     * Deletes [entries] for good. Anything outside the scanned roots and the own cache folders is
     * refused, so a wrong path can never reach other files. Freed bytes are counted from files that
     * were really deleted, never from the scan sizes.
     */
    fun delete(
        entries: List<JunkEntry>,
        isCancelled: () -> Boolean = { false },
        onProgress: (freedBytes: Long, done: Int) -> Unit = { _, _ -> },
    ): JunkDeleteResult {
        val allowed = (roots + ownCacheDirs).map { it.canonicalFile }
        var freed = 0L
        var deleted = 0
        var failed = 0
        for (index in entries.indices) {
            if (isCancelled()) break
            val entry = entries[index]
            val file = File(entry.path)
            if (!isInside(file, allowed)) {
                failed++
                continue
            }
            freed += deleteTree(file)
            if (file.exists()) failed++ else deleted++
            onProgress(freed, index + 1)
        }
        return JunkDeleteResult(freed, deleted, failed)
    }

    private fun isInside(file: File, allowed: List<File>): Boolean {
        val path = runCatching { file.canonicalFile.path }.getOrNull() ?: return false
        return allowed.any { path.startsWith(it.path + File.separator) }
    }

    /** Deletes a file or folder and returns the bytes of the files that were really deleted. */
    private fun deleteTree(file: File): Long {
        if (isSymlink(file)) {
            file.delete()
            return 0L
        }
        var freed = 0L
        if (file.isDirectory) {
            file.listFiles()?.forEach { freed += deleteTree(it) }
            file.delete()
        } else {
            val length = file.length()
            if (file.delete()) freed += length
        }
        return freed
    }

    private fun sizeOf(file: File): Long {
        if (isSymlink(file)) return 0L
        if (!file.isDirectory) return file.length()
        return file.listFiles()?.sumOf { sizeOf(it) } ?: 0L
    }

    private fun isSymlink(file: File): Boolean = runCatching { Files.isSymbolicLink(file.toPath()) }.getOrDefault(false)

    private companion object {
        const val PROGRESS_EVERY = 200
        const val TRASH_PREFIX = ".trashed-"
        val CHAT_BASES = listOf(
            "WhatsApp/Media",
            "Android/media/com.whatsapp/WhatsApp/Media",
            "WhatsApp Business/Media",
            "Android/media/com.whatsapp.w4b/WhatsApp Business/Media",
        )
        val CHAT_FOLDERS = listOf(
            "WhatsApp Animated Gifs", "WhatsApp Stickers", "WhatsApp Profile Photos",
            "WhatsApp Business Animated Gifs", "WhatsApp Business Stickers", "WhatsApp Business Profile Photos",
        )
        val TEMP_EXTENSIONS = setOf("tmp", "temp", "log", "crdownload", "part", "partial")

        /** Standard top-level folders: never listed as empty, whatever they hold. */
        val PROTECTED_TOP_LEVEL = setOf(
            "DCIM", "Pictures", "Download", "Downloads", "Movies", "Music", "Documents", "Alarms",
            "Notifications", "Podcasts", "Ringtones", "Audiobooks", "Recordings", "Android",
        )
    }
}
