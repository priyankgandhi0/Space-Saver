package com.app.spacesaver.data.model

import android.content.ContentUris
import android.net.Uri
import android.provider.MediaStore

/** Real device numbers only. Nothing here is estimated or invented. */
data class StorageSummary(val totalBytes: Long, val freeBytes: Long) {
    val usedBytes: Long get() = (totalBytes - freeBytes).coerceAtLeast(0L)
    val usedFraction: Float
        get() = if (totalBytes <= 0L) 0f else (usedBytes.toFloat() / totalBytes).coerceIn(0f, 1f)
}

enum class MediaType {
    Image, Video, Audio,

    /** Documents, archives, APKs and any other non-media file, from folders the user picked. */
    Other;

    /** A getter, not a constructor value, so this enum loads in plain JVM tests. */
    val collectionUri: Uri
        get() = when (this) {
            Image -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            Video -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            Audio -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            Other -> MediaStore.Files.getContentUri("external")
        }
}

data class MediaItem(
    val id: Long,
    val name: String,
    val folder: String,
    /** Seconds since epoch, as stored by MediaStore. 0 if unknown. */
    val dateModifiedSec: Long,
    val sizeBytes: Long,
    val type: MediaType,
    /** Set for documents found in a folder the user picked; their [id] is a hash of this address. */
    val sourceUri: Uri? = null,
    /** Only set for files from picked folders, whose [type] is always Other. Used to tell photos from documents. */
    val mimeType: String = "",
) {
    /**
     * What kind of file this is for the type filter. Differs from [type] only for files from picked folders,
     * which are all [MediaType.Other] because they are deleted differently from MediaStore items.
     */
    val category: MediaType
        get() = when {
            sourceUri == null -> type
            mimeType.startsWith("image/") -> MediaType.Image
            mimeType.startsWith("video/") -> MediaType.Video
            mimeType.startsWith("audio/") -> MediaType.Audio
            else -> MediaType.Other
        }

    /** Built on demand, so plain JVM tests can create items without Android classes. */
    val uri: Uri get() = sourceUri ?: ContentUris.withAppendedId(type.collectionUri, id)
}

/** Total size of readable media. When access is partial these cover only the selected items. */
data class MediaTotals(val photosBytes: Long, val videosBytes: Long, val audioBytes: Long)

data class AppInfo(
    val packageName: String,
    val label: String,
    val isSystem: Boolean,
    /** Null means no usage recorded (or usage access not granted). Never say "never used". */
    val lastUsedMillis: Long?,
    /** Null means the size is unknown (usage access missing or the query failed). */
    val appBytes: Long?,
    val cacheBytes: Long?,
)
