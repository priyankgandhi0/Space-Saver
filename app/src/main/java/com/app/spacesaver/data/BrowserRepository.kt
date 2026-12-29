package com.app.spacesaver.data

import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import android.webkit.MimeTypeMap
import com.app.spacesaver.data.model.StorageSummary
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.Files

/** One mounted storage: the phone's own storage, or an SD card or USB drive. [label] is null for the phone's own. */
data class StorageRoot(val path: String, val label: String?, val isPrimary: Boolean)

data class StorageLocation(val root: StorageRoot, val summary: StorageSummary)

/** One file or folder in a listing. A folder's [sizeBytes] is 0 (never measured) and [childCount] is its direct items. */
data class BrowserEntry(
    val path: String,
    val name: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val modifiedMs: Long,
    val childCount: Int,
    val mimeType: String,
)

enum class BrowserSort { Name, Date, Size }

/**
 * A type of file the browser can list across every folder. Photos, videos and audio are matched by mime type;
 * documents and installers by extension; Recent is any file changed in the last [RECENT_DAYS] days.
 */
enum class BrowserCategory {
    Photos, Videos, Audio, Documents, Apks, Recent;

    /** [modifiedMs] is only read for [Recent], so callers may pass 0 for the other types. */
    fun matches(name: String, mime: String, modifiedMs: Long = 0L, nowMs: Long = 0L): Boolean = when (this) {
        Photos -> mime.startsWith("image/")
        Videos -> mime.startsWith("video/")
        Audio -> mime.startsWith("audio/")
        Documents -> name.substringAfterLast('.', "").lowercase() in documentExtensions
        Apks -> name.substringAfterLast('.', "").equals("apk", ignoreCase = true)
        Recent -> modifiedMs >= nowMs - RECENT_DAYS * 24L * 60 * 60 * 1000
    }

    companion object {
        const val RECENT_DAYS = 7

        private val documentExtensions = setOf(
            "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "csv", "rtf", "odt", "ods", "odp", "epub",
        )

        /** From a route value such as "photos"; null for anything else. */
        fun fromKey(key: String?): BrowserCategory? = entries.firstOrNull { it.name.equals(key, ignoreCase = true) }
    }
}

/**
 * Lists folders and searches by name. Needs no Android services, so it can be unit tested with a temp folder.
 * Hidden names (starting with ".") and symbolic links are skipped, and the search never enters the top-level
 * `Android` folder of the phone's own storage (other apps' data).
 */
class BrowserFiles(
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val mimeOf: (String) -> String = ::mimeFromName,
    private val now: () -> Long = System::currentTimeMillis,
) {
    /** Folders first, then files, each group ordered by [sort]. */
    suspend fun list(dir: File, sort: BrowserSort): List<BrowserEntry> = withContext(io) {
        val children = dir.listFiles() ?: return@withContext emptyList()
        val entries = mutableListOf<BrowserEntry>()
        for (child in children) {
            currentCoroutineContext().ensureActive()
            if (child.name.startsWith(".") || isSymlink(child)) continue
            entries += entryOf(child)
        }
        entries.sortedWith(comparator(sort))
    }

    /**
     * Files and folders under [root] whose name contains [query] (any case), up to [limit].
     * [skipAndroidAt] is the storage top whose `Android` folder is not entered.
     */
    suspend fun search(root: File, query: String, skipAndroidAt: File? = null, limit: Int = 300): List<BrowserEntry> =
        withContext(io) {
            val needle = query.trim().lowercase()
            if (needle.isEmpty()) return@withContext emptyList()
            val out = mutableListOf<BrowserEntry>()
            searchIn(root, root.path == skipAndroidAt?.path, needle, limit, out)
            out.sortedWith(comparator(BrowserSort.Name))
        }

    /**
     * Every file of [category] under [root], up to [limit], in no particular order. Same skips as [search]: hidden
     * names, symlinks and the top-level `Android` folder of [skipAndroidAt].
     */
    suspend fun byCategory(root: File, category: BrowserCategory, skipAndroidAt: File? = null, limit: Int = 5000): List<BrowserEntry> =
        withContext(io) {
            val out = mutableListOf<BrowserEntry>()
            walk(root, root.path == skipAndroidAt?.path, category, limit, out)
            out
        }

    private suspend fun walk(dir: File, isStorageTop: Boolean, category: BrowserCategory, limit: Int, out: MutableList<BrowserEntry>) {
        val children = dir.listFiles() ?: return
        for (child in children) {
            currentCoroutineContext().ensureActive()
            if (out.size >= limit) return
            val name = child.name
            if (name.startsWith(".") || isSymlink(child)) continue
            if (child.isDirectory) {
                if (!(isStorageTop && name == "Android")) walk(child, isStorageTop = false, category, limit, out)
            } else {
                val modified = if (category == BrowserCategory.Recent) child.lastModified() else 0L
                if (category.matches(name, mimeOf(name), modified, now())) out += entryOf(child)
            }
        }
    }

    private suspend fun searchIn(dir: File, isStorageTop: Boolean, needle: String, limit: Int, out: MutableList<BrowserEntry>) {
        val children = dir.listFiles() ?: return
        for (child in children) {
            currentCoroutineContext().ensureActive()
            if (out.size >= limit) return
            val name = child.name
            if (name.startsWith(".") || isSymlink(child)) continue
            if (name.lowercase().contains(needle)) out += entryOf(child)
            if (child.isDirectory && !(isStorageTop && name == "Android")) {
                searchIn(child, isStorageTop = false, needle, limit, out)
            }
        }
    }

    private fun entryOf(file: File): BrowserEntry {
        val isDir = file.isDirectory
        return BrowserEntry(
            path = file.path,
            name = file.name,
            isDirectory = isDir,
            sizeBytes = if (isDir) 0L else file.length(),
            modifiedMs = file.lastModified(),
            childCount = if (isDir) file.list()?.count { !it.startsWith(".") } ?: 0 else 0,
            mimeType = if (isDir) "" else mimeOf(file.name),
        )
    }

    private fun isSymlink(file: File): Boolean = runCatching { Files.isSymbolicLink(file.toPath()) }.getOrDefault(false)

    companion object {
        fun comparator(sort: BrowserSort): Comparator<BrowserEntry> {
            val byName = compareBy<BrowserEntry, String>(String.CASE_INSENSITIVE_ORDER) { it.name }
            val foldersFirst = compareBy<BrowserEntry> { !it.isDirectory }
            return when (sort) {
                BrowserSort.Name -> foldersFirst.then(byName)
                BrowserSort.Date -> foldersFirst.thenByDescending { it.modifiedMs }.then(byName)
                BrowserSort.Size -> foldersFirst.thenByDescending { it.sizeBytes }.then(byName)
            }
        }
    }
}

private fun mimeFromName(name: String): String =
    MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substringAfterLast('.', "").lowercase()).orEmpty()

/** Storages and the file manager's listing and search. Folder access needs All files access (see JunkAccess); the caller checks it. */
class BrowserRepository(
    private val context: Context,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val primaryRoot: () -> File = { Environment.getExternalStorageDirectory() },
) {
    private val files = BrowserFiles(io)

    /** The phone's own storage first, then any mounted SD card or USB drive (Android 11 and later). */
    fun roots(): List<StorageRoot> {
        val out = mutableListOf(StorageRoot(primaryRoot().path, null, isPrimary = true))
        if (Build.VERSION.SDK_INT >= 30) {
            val manager = context.getSystemService(StorageManager::class.java)
            manager?.storageVolumes.orEmpty()
                .filter { !it.isPrimary && it.state == Environment.MEDIA_MOUNTED }
                .forEach { volume ->
                    volume.directory?.let { out += StorageRoot(it.path, volume.getDescription(context), isPrimary = false) }
                }
        }
        return out
    }

    suspend fun locations(): List<StorageLocation> = withContext(io) {
        roots().map { root ->
            val dir = File(root.path)
            StorageLocation(root, StorageSummary(totalBytes = dir.totalSpace, freeBytes = dir.freeSpace))
        }
    }

    suspend fun list(dir: File, sort: BrowserSort): List<BrowserEntry> = files.list(dir, sort)

    suspend fun search(root: File, query: String): List<BrowserEntry> = files.search(root, query, skipAndroidAt = primaryRoot())

    /** Every file of [category] on every storage, sorted by [sort]. */
    suspend fun byCategory(category: BrowserCategory, sort: BrowserSort): List<BrowserEntry> =
        roots().flatMap { files.byCategory(File(it.path), category, skipAndroidAt = primaryRoot()) }
            .sortedWith(BrowserFiles.comparator(sort))
}
