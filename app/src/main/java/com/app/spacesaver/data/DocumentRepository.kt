package com.app.spacesaver.data

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.webkit.MimeTypeMap
import com.app.spacesaver.data.model.MediaItem
import com.app.spacesaver.data.model.MediaKey
import com.app.spacesaver.data.model.MediaType
import com.app.spacesaver.data.permissions.JunkAccess
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.Files

/**
 * Documents and other non-media files anywhere on shared storage. Needs All files access
 * (see [JunkAccess]); without it every function returns nothing.
 *
 * Photos, videos and audio are skipped here: they come from [MediaRepository], so nothing is listed
 * twice. The top-level `Android` folder (other apps' data) and symbolic links are never entered.
 */
class DocumentRepository(
    private val context: Context,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val root: () -> File = { Environment.getExternalStorageDirectory() },
) {
    /** True when All files access is on, so documents can be listed and deleted. */
    fun hasAccess(): Boolean = JunkAccess.granted(context)

    /** Non-media files of at least [minBytes], biggest first. */
    suspend fun largeItems(minBytes: Long, limit: Int = 500, showHidden: Boolean = false): List<MediaItem> = collect(
        minBytes, includeMedia = false, showHidden = showHidden,
    ).sortedByDescending { it.sizeBytes }.take(limit)

    /** Every file (any type, media included), biggest first. For the Folder scan screen. */
    suspend fun allFiles(limit: Int = 1000, showHidden: Boolean = false): List<MediaItem> = collect(
        1L, includeMedia = true, showHidden = showHidden,
    ).sortedByDescending { it.sizeBytes }.take(limit)

    /** Total size of every document and other non-media file. */
    suspend fun totalBytes(): Long = collect(1L, includeMedia = false, showHidden = false).sumOf { it.sizeBytes }

    private suspend fun collect(minBytes: Long, includeMedia: Boolean, showHidden: Boolean): List<MediaItem> =
        withContext(io) {
            if (!hasAccess()) return@withContext emptyList()
            val out = mutableListOf<MediaItem>()
            walk(root(), isRoot = true, minBytes, includeMedia, showHidden, out)
            out
        }

    private suspend fun walk(
        dir: File,
        isRoot: Boolean,
        minBytes: Long,
        includeMedia: Boolean,
        showHidden: Boolean,
        out: MutableList<MediaItem>,
    ) {
        currentCoroutineContext().ensureActive()
        val children = dir.listFiles() ?: return
        for (child in children) {
            currentCoroutineContext().ensureActive()
            val name = child.name
            // Hidden names (e.g. DCIM/.globalTrash, a gallery's recycle bin) are skipped unless asked for.
            if (!showHidden && name.startsWith(".")) continue
            if (isSymlink(child)) continue
            if (child.isDirectory) {
                if (isRoot && name == "Android") continue
                walk(child, isRoot = false, minBytes, includeMedia, showHidden, out)
                continue
            }
            val size = child.length()
            if (size < minBytes) continue
            val mime = mimeOf(name)
            if (!includeMedia && isMedia(mime)) continue
            out += MediaItem(
                id = stableId(child.path),
                name = name,
                folder = dir.name,
                dateModifiedSec = child.lastModified() / 1000L,
                sizeBytes = size,
                type = MediaType.Other,
                sourceUri = Uri.fromFile(child),
                mimeType = mime,
            )
        }
    }

    private fun mimeOf(name: String): String =
        MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substringAfterLast('.', "").lowercase()).orEmpty()

    private fun isMedia(mime: String) =
        mime.startsWith("image/") || mime.startsWith("video/") || mime.startsWith("audio/")

    private fun isSymlink(file: File): Boolean = runCatching { Files.isSymbolicLink(file.toPath()) }.getOrDefault(false)

    /** Keys of [items] that still exist. A file that is gone counts as removed. */
    suspend fun presentKeys(items: List<MediaItem>): Set<MediaKey> = withContext(io) {
        items.filter { item ->
            currentCoroutineContext().ensureActive()
            val path = item.sourceUri?.path ?: return@filter false
            File(path).exists()
        }.map { MediaKey(it.type, it.id) }.toSet()
    }

    /**
     * Permanent. The caller must have asked the user first. Only files under shared storage are touched.
     * Failures are found later by [presentKeys].
     */
    suspend fun delete(items: List<MediaItem>) = withContext(io) {
        val base = runCatching { root().canonicalFile.path + File.separator }.getOrNull() ?: return@withContext
        items.forEach { item ->
            currentCoroutineContext().ensureActive()
            val path = item.sourceUri?.path ?: return@forEach
            val file = File(path)
            val inside = runCatching { file.canonicalFile.path.startsWith(base) }.getOrDefault(false)
            if (inside && file.isFile) file.delete()
        }
    }

    /** 64-bit hash of the path, so a file keeps the same id between scans. */
    private fun stableId(path: String): Long {
        var h = -3750763034362895579L
        path.forEach { ch -> h = (h xor ch.code.toLong()) * 1099511628211L }
        return h
    }
}
