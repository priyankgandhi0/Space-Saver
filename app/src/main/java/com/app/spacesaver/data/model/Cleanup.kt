package com.app.spacesaver.data.model

/** MediaStore ids are only unique within one collection, so images, videos and audio need the type too. */
data class MediaKey(val type: MediaType, val id: Long)

val MediaItem.key: MediaKey get() = MediaKey(type, id)

fun List<MediaItem>.totalBytes(): Long = sumOf { it.sizeBytes }

/**
 * What the user ticked. Starts empty: nothing is ever preselected.
 * Immutable so every change is a new value that screens can observe.
 */
data class Selection(val keys: Set<MediaKey> = emptySet()) {
    fun isSelected(key: MediaKey): Boolean = key in keys
    fun toggle(key: MediaKey): Selection = Selection(if (key in keys) keys - key else keys + key)
    fun with(more: Collection<MediaKey>): Selection = Selection(keys + more)
    fun without(fewer: Collection<MediaKey>): Selection = Selection(keys - fewer.toSet())

    /** Selected items taken from [items]. Keys that are no longer in the list are ignored. */
    fun pick(items: List<MediaItem>): List<MediaItem> = items.filter { it.key in keys }
}

/**
 * Outcome of a deletion, built only from what MediaStore still reports afterwards.
 * [removed] are items that are really gone from the normal media listing; [failed] are the rest.
 */
data class CleanupResult(
    val removed: List<MediaItem>,
    val failed: List<MediaItem>,
    /** True when items went to the system Trash (Android 11+), false when permanently deleted. */
    val usedTrash: Boolean,
) {
    val removedBytes: Long get() = removed.totalBytes()
}

/**
 * Counts an item as removed only if it is missing from [stillPresent].
 * If the check itself failed, pass every requested key as present: we never claim a deletion we could not confirm.
 */
fun reconcile(requested: List<MediaItem>, stillPresent: Set<MediaKey>, usedTrash: Boolean): CleanupResult {
    val (failed, removed) = requested.partition { it.key in stillPresent }
    return CleanupResult(removed = removed, failed = failed, usedTrash = usedTrash)
}
