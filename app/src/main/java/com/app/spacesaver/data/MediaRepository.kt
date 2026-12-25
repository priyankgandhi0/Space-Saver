package com.app.spacesaver.data

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import com.app.spacesaver.data.model.MediaItem
import com.app.spacesaver.data.model.MediaKey
import com.app.spacesaver.data.model.MediaTotals
import com.app.spacesaver.data.model.MediaType
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import kotlinx.coroutines.currentCoroutineContext

/**
 * Read-only MediaStore queries. Callers must check [com.app.spacesaver.data.permissions.AccessChecker]
 * first; without permission MediaStore returns only this app's own files (usually nothing).
 * With Android 14 partial access it returns only the items the user selected.
 *
 * This class never deletes anything.
 */
class MediaRepository(
    context: Context,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    private val resolver: ContentResolver = context.contentResolver

    private fun collection(type: MediaType): Uri = type.collectionUri

    /** Sum of real file sizes per media kind. */
    suspend fun totals(): MediaTotals = withContext(io) {
        MediaTotals(
            photosBytes = sumSizes(MediaType.Image),
            videosBytes = sumSizes(MediaType.Video),
            audioBytes = sumSizes(MediaType.Audio),
        )
    }

    /** Largest items of [types] at or above [minBytes], biggest first. */
    suspend fun largeItems(
        types: Set<MediaType>,
        minBytes: Long,
        limit: Int = 500,
    ): List<MediaItem> = withContext(io) {
        // Documents (MediaType.Other) are not read here; see DocumentRepository.
        types.filter { it != MediaType.Other }.flatMap { type ->
            query(type, "${MediaStore.MediaColumns.SIZE} >= ?", arrayOf(minBytes.toString()), limit)
        }
            .sortedByDescending { it.sizeBytes }
            .take(limit)
    }

    /** Every non-empty photo, video and audio file of [types], for duplicate detection. No size limit. */
    suspend fun allItems(types: Set<MediaType>): List<MediaItem> = withContext(io) {
        types.filter { it != MediaType.Other }.flatMap { query(it, "${MediaStore.MediaColumns.SIZE} > 0", emptyArray(), 0) }
    }

    /**
     * SHA-256 of [item]'s content, or of its first [firstBytes] bytes if given. Null if the file cannot be read,
     * so an unreadable file is never treated as a duplicate.
     */
    suspend fun hash(item: MediaItem, firstBytes: Long? = null): String? = withContext(io) {
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            val stream = resolver.openInputStream(item.uri) ?: return@withContext null
            stream.use { input ->
                val buffer = ByteArray(64 * 1024)
                var left = firstBytes ?: Long.MAX_VALUE
                while (left > 0) {
                    currentCoroutineContext().ensureActive()
                    val n = input.read(buffer, 0, minOf(buffer.size.toLong(), left).toInt())
                    if (n < 0) break
                    digest.update(buffer, 0, n)
                    left -= n
                }
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        }
    }

    /** Images in a Screenshots folder, newest first. */
    suspend fun screenshots(limit: Int = 5000): List<MediaItem> = withContext(io) {
        val (selection, args) = if (Build.VERSION.SDK_INT >= 29) {
            "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?" to arrayOf("%Screenshots%")
        } else {
            @Suppress("DEPRECATION")
            "${MediaStore.MediaColumns.DATA} LIKE ?" to arrayOf("%/Screenshots/%")
        }
        query(MediaType.Image, selection, args, limit, sortBySize = false)
    }

    /**
     * Android 11+: a system request that asks the user to confirm moving [uris] to Trash.
     * Nothing is touched until the user approves in the system dialog.
     */
    @RequiresApi(30)
    fun trashRequest(uris: Collection<Uri>): IntentSender =
        MediaStore.createTrashRequest(resolver, uris, true).intentSender

    /**
     * Android 11+: a system request that asks the user to confirm putting [uris] back from Trash.
     * Nothing is touched until the user approves in the system dialog.
     */
    @RequiresApi(30)
    fun restoreRequest(uris: Collection<Uri>): IntentSender =
        MediaStore.createTrashRequest(resolver, uris, false).intentSender

    /**
     * Android 10 and older have no Trash or system confirmation. The caller must ask the user first.
     * Files this app cannot delete are skipped; use [presentKeys] afterwards to see what is really gone.
     */
    suspend fun deleteLegacy(items: List<MediaItem>) = withContext(io) {
        items.forEach {
            currentCoroutineContext().ensureActive()
            try {
                resolver.delete(it.uri, null, null)
            } catch (_: SecurityException) {
                // Not ours to delete without a per-file prompt; reported as not removed.
            }
        }
    }

    /**
     * Keys of [items] that MediaStore still lists. Trashed items are not listed on Android 11+.
     * Throws if MediaStore cannot be queried, so the caller never assumes a deletion.
     */
    suspend fun presentKeys(items: List<MediaItem>): Set<MediaKey> = withContext(io) {
        val found = mutableSetOf<MediaKey>()
        items.groupBy { it.type }.forEach { (type, group) ->
            group.chunked(500).forEach { chunk ->
                currentCoroutineContext().ensureActive()
                val marks = chunk.joinToString(",") { "?" }
                val args = baseArgs(
                    "${MediaStore.MediaColumns._ID} IN ($marks)",
                    chunk.map { it.id.toString() }.toTypedArray(),
                    0, MediaStore.MediaColumns._ID, descending = false,
                )
                val cursor = resolver.query(collection(type), arrayOf(MediaStore.MediaColumns._ID), args, null)
                    ?: throw IllegalStateException("MediaStore query returned null")
                cursor.use { c ->
                    val idCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                    while (c.moveToNext()) found += MediaKey(type, c.getLong(idCol))
                }
            }
        }
        found
    }

    private suspend fun sumSizes(type: MediaType): Long {
        var total = 0L
        resolver.query(
            collection(type), arrayOf(MediaStore.MediaColumns.SIZE),
            baseArgs(null, null, 0, MediaStore.MediaColumns.SIZE, descending = false), null,
        )?.use { c ->
            val sizeCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
            while (c.moveToNext()) {
                currentCoroutineContext().ensureActive()
                total += c.getLong(sizeCol)
            }
        }
        return total
    }

    private suspend fun query(
        type: MediaType,
        selection: String,
        selectionArgs: Array<String>,
        limit: Int,
        sortBySize: Boolean = true,
    ): List<MediaItem> {
        val base = collection(type)
        val projection = buildList {
            add(MediaStore.MediaColumns._ID)
            add(MediaStore.MediaColumns.DISPLAY_NAME)
            add(MediaStore.MediaColumns.SIZE)
            add(MediaStore.MediaColumns.DATE_MODIFIED)
            if (Build.VERSION.SDK_INT >= 29) add(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
            else @Suppress("DEPRECATION") add(MediaStore.MediaColumns.DATA)
        }.toTypedArray()
        val sortColumn = if (sortBySize) MediaStore.MediaColumns.SIZE else MediaStore.MediaColumns.DATE_MODIFIED
        val args = baseArgs(selection, selectionArgs, limit, sortColumn, descending = true)

        val items = mutableListOf<MediaItem>()
        resolver.query(base, projection, args, null)?.use { c ->
            val idCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val nameCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
            val sizeCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
            val dateCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_MODIFIED)
            val folderCol = if (Build.VERSION.SDK_INT >= 29) {
                c.getColumnIndexOrThrow(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
            } else {
                @Suppress("DEPRECATION") c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATA)
            }
            while (c.moveToNext()) {
                currentCoroutineContext().ensureActive()
                val id = c.getLong(idCol)
                val rawFolder = c.getString(folderCol)
                val folder = if (Build.VERSION.SDK_INT >= 29) rawFolder.orEmpty()
                else rawFolder?.let { File(it).parentFile?.name }.orEmpty()
                items += MediaItem(
                    id = id,
                    name = c.getString(nameCol) ?: "",
                    folder = folder,
                    dateModifiedSec = c.getLong(dateCol),
                    sizeBytes = c.getLong(sizeCol),
                    type = type,
                )
            }
        }
        return items
    }

    /** Query arguments shared by all queries. Excludes pending files on Android 10+. */
    private fun baseArgs(
        selection: String?,
        selectionArgs: Array<String>?,
        limit: Int,
        sortColumn: String,
        descending: Boolean,
    ): Bundle {
        val fullSelection = buildList {
            if (selection != null) add("($selection)")
            if (Build.VERSION.SDK_INT >= 29) add("${MediaStore.MediaColumns.IS_PENDING} = 0")
        }.joinToString(" AND ")
        return Bundle().apply {
            if (fullSelection.isNotEmpty()) putString(ContentResolver.QUERY_ARG_SQL_SELECTION, fullSelection)
            if (selectionArgs != null) putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, selectionArgs)
            putStringArray(ContentResolver.QUERY_ARG_SORT_COLUMNS, arrayOf(sortColumn))
            putInt(
                ContentResolver.QUERY_ARG_SORT_DIRECTION,
                if (descending) ContentResolver.QUERY_SORT_DIRECTION_DESCENDING
                else ContentResolver.QUERY_SORT_DIRECTION_ASCENDING,
            )
            if (limit > 0) putInt(ContentResolver.QUERY_ARG_LIMIT, limit)
        }
    }
}
