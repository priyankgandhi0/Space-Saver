package com.app.spacesaver.data

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import com.app.spacesaver.data.model.MediaItem
import com.app.spacesaver.data.model.MediaKey
import com.app.spacesaver.data.model.MediaType
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException

/**
 * Documents and other non-media files, found only inside folders the user picked with Android's
 * folder picker (Storage Access Framework). This needs no special Play permission.
 *
 * Photos, videos and audio inside those folders are skipped here: they come from [MediaRepository],
 * so nothing is listed twice. Android 11+ does not let users pick the root of storage or the Download
 * folder itself, but subfolders of them (and Documents) can be picked.
 */
class DocumentRepository(
    context: Context,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    private val resolver: ContentResolver = context.contentResolver

    /** Folders the user picked and Android still lets us read and delete in. */
    fun folders(): List<Uri> = resolver.persistedUriPermissions
        .filter { it.isReadPermission && it.isWritePermission && DocumentsContract.isTreeUri(it.uri) }
        .map { it.uri }

    /** Short readable name of a picked folder, e.g. "Documents/Reports". */
    fun folderName(tree: Uri): String =
        DocumentsContract.getTreeDocumentId(tree).substringAfter(':').ifEmpty { "Storage" }

    /** Stops scanning [tree] and gives the access back to Android. Nothing in the folder is touched. */
    fun removeFolder(tree: Uri) {
        try {
            resolver.releasePersistableUriPermission(
                tree,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        } catch (_: SecurityException) {
            // Access was already gone.
        }
    }

    /** Keeps access to [tree] across restarts. Call with the result of the folder picker. */
    fun addFolder(tree: Uri) {
        resolver.takePersistableUriPermission(
            tree,
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
        )
    }

    /** Non-media files of at least [minBytes] in the picked folders, biggest first. */
    suspend fun largeItems(minBytes: Long, limit: Int = 500, showHidden: Boolean = false): List<MediaItem> = withContext(io) {
        val found = mutableListOf<MediaItem>()
        folders().forEach { tree ->
            val rootId = DocumentsContract.getTreeDocumentId(tree)
            walk(tree, rootId, rootId.substringAfterLast(':').substringAfterLast('/'), minBytes, found, showHidden = showHidden)
        }
        found.distinctBy { it.id }.sortedByDescending { it.sizeBytes }.take(limit)
    }

    /** Every file (any type, media included) in the picked folders, biggest first. For the Folder scan screen. */
    suspend fun allFiles(limit: Int = 1000, showHidden: Boolean = false): List<MediaItem> = withContext(io) {
        val found = mutableListOf<MediaItem>()
        folders().forEach { tree ->
            val rootId = DocumentsContract.getTreeDocumentId(tree)
            walk(tree, rootId, rootId.substringAfterLast(':').substringAfterLast('/'), 1L, found, includeMedia = true, showHidden = showHidden)
        }
        found.distinctBy { it.id }.sortedByDescending { it.sizeBytes }.take(limit)
    }

    /** Total size of every document and other non-media file in the picked folders. */
    suspend fun totalBytes(): Long = withContext(io) {
        val found = mutableListOf<MediaItem>()
        folders().forEach { tree ->
            val rootId = DocumentsContract.getTreeDocumentId(tree)
            walk(tree, rootId, "", 1L, found)
        }
        // The same file can be reached through two picked folders (a folder and its subfolder).
        found.distinctBy { it.id }.sumOf { it.sizeBytes }
    }

    private suspend fun walk(tree: Uri, parentId: String, folderName: String, minBytes: Long, out: MutableList<MediaItem>, includeMedia: Boolean = false, showHidden: Boolean = false) {
        currentCoroutineContext().ensureActive()
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        )
        val subfolders = mutableListOf<Pair<String, String>>()
        resolver.query(children, projection, null, null, null)?.use { c ->
            while (c.moveToNext()) {
                currentCoroutineContext().ensureActive()
                val docId = c.getString(0)
                val name = c.getString(1).orEmpty()
                val size = if (c.isNull(2)) 0L else c.getLong(2)
                val mime = c.getString(3).orEmpty()
                val modifiedMs = if (c.isNull(4)) 0L else c.getLong(4)
                when {
                    // Hidden names (e.g. DCIM/.globalTrash, a gallery's recycle bin) are skipped unless asked for.
                    !showHidden && name.startsWith(".") -> Unit
                    mime == DocumentsContract.Document.MIME_TYPE_DIR -> subfolders += docId to name
                    (!includeMedia && isMedia(mime)) || size < minBytes -> Unit
                    else -> {
                        val uri = DocumentsContract.buildDocumentUriUsingTree(tree, docId)
                        out += MediaItem(
                            id = stableId(uri),
                            name = name,
                            folder = folderName,
                            dateModifiedSec = modifiedMs / 1000L,
                            sizeBytes = size,
                            type = MediaType.Other,
                            sourceUri = uri,
                            mimeType = mime,
                        )
                    }
                }
            }
        }
        subfolders.forEach { (id, name) -> walk(tree, id, name, minBytes, out, includeMedia, showHidden) }
    }

    private fun isMedia(mime: String) =
        mime.startsWith("image/") || mime.startsWith("video/") || mime.startsWith("audio/")

    /**
     * Keys of [items] that still exist. Throws if that cannot be checked, so the caller never
     * assumes a deletion. A missing document counts as gone; any other failure propagates.
     */
    suspend fun presentKeys(items: List<MediaItem>): Set<MediaKey> = withContext(io) {
        items.filter { item ->
            currentCoroutineContext().ensureActive()
            val uri = item.sourceUri ?: return@filter false
            try {
                val cursor = resolver.query(uri, arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID), null, null, null)
                    ?: throw IllegalStateException("Document query returned null")
                cursor.use { it.moveToFirst() }
            } catch (_: FileNotFoundException) {
                false
            } catch (_: IllegalArgumentException) {
                false
            }
        }.map { MediaKey(it.type, it.id) }.toSet()
    }

    /** Permanent. The caller must have asked the user first. Failures are found later by [presentKeys]. */
    suspend fun delete(items: List<MediaItem>) = withContext(io) {
        items.forEach { item ->
            currentCoroutineContext().ensureActive()
            val uri = item.sourceUri ?: return@forEach
            try {
                DocumentsContract.deleteDocument(resolver, uri)
            } catch (_: Exception) {
                // Reported as not removed when presentKeys still finds it.
            }
        }
    }

    /** 64-bit hash of the document address, so a document keeps the same id between scans. */
    private fun stableId(uri: Uri): Long {
        var h = -3750763034362895579L
        uri.toString().forEach { ch -> h = (h xor ch.code.toLong()) * 1099511628211L }
        return h
    }
}
